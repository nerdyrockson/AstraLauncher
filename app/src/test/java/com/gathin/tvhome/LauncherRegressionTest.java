package com.gathin.tvhome;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class LauncherRegressionTest {
    @Test public void animationPresetsKeepClassicTimingAndSafeFallbacks(){
        assertEquals(AnimationStyle.CLASSIC,AnimationStyle.resolve(null));
        assertEquals(AnimationStyle.CLASSIC,AnimationStyle.resolve("unknown"));
        for(AnimationStyle style:AnimationStyle.values())assertEquals(style,AnimationStyle.resolve(style.name()));
        assertEquals(160,AnimationStyle.CLASSIC.ms(160));
        assertTrue(AnimationStyle.SNAPPY.ms(160)<160);
        assertTrue(AnimationStyle.SMOOTH.ms(160)>160);
        assertTrue(AnimationStyle.SPRING.damping(false)<1f);
    }
    @Test public void screensaverTimeoutHonorsOffAndThemeDefaults(){
        assertEquals(10,Config.chosenTimeout(-1,10));
        assertEquals(7,Config.chosenTimeout(1441,7));
        for(int minutes:new int[]{0,1,2,3,5,10,15,20,30,60,1440})
            assertEquals(minutes,Config.chosenTimeout(minutes,10));
    }

    @Test public void retiredPacksResolveToAvailableStyles(){
        assertEquals(IconPack.AURORA,IconPack.resolve("FLUX",false));
        assertEquals(IconPack.AURORA,IconPack.resolve("LABELED",false));
        assertEquals(IconPack.SMOKED,IconPack.resolve("ICON_TEXT",false));
        assertEquals(5,IconPack.values().length);
    }

    @Test public void dockMagnificationRespectsMotionSettings(){
        assertEquals(1f,AppAdapter.tileScale(false,true,false,true),0f);
        assertEquals(1.12f,AppAdapter.tileScale(true,true,true,true),0f);
        assertEquals(1.10f,AppAdapter.tileScale(true,false,false,false),0f);
        assertEquals(1.17f,AppAdapter.tileScale(true,true,false,true),0f);
    }

    @Test public void legacyPackSelections(){
        assertEquals(IconPack.AURORA,IconPack.resolve(null,true));
        assertEquals(IconPack.ORIGINAL,IconPack.resolve(null,false));
        assertEquals(IconPack.ORIGINAL,IconPack.resolve("UNKNOWN",true));
        for(IconPack pack:IconPack.values()) assertEquals(pack,IconPack.resolve(pack.name(),true));
    }

    @Test public void splitOnlyForContinueWatching(){
        assertEquals(WidgetStyle.SPLIT,WidgetStyle.SPOTLIGHT.next(true));
        assertEquals(WidgetStyle.STUDIO,WidgetStyle.SPOTLIGHT.next(false));
        assertEquals(WidgetStyle.STUDIO,WidgetStyle.SPLIT.next(true));
        assertEquals(WidgetStyle.ORIGINAL,WidgetStyle.STUDIO.next(false));
        assertEquals(WidgetStyle.SPOTLIGHT,WidgetStyle.ORIGINAL.next(true));
    }

    @Test public void clockDriftsWithinSafeArea(){
        float[] last=ClockScene.offset(0,1920,1080,800,360);
        assertArrayEquals(new float[]{0,0},last,0);
        for(int i=1;i<=360;i++){
            float[] point=ClockScene.offset(i,1920,1080,800,360);
            assertFalse(Arrays.equals(last,point));
            assertTrue(Math.abs(point[0])<=397 && Math.abs(point[1])<=274);
            last=point;
        }
    }

    @Test public void noDriftWhenFull(){
        assertArrayEquals(new float[]{0,0},ClockScene.offset(7,800,360,800,360),0);
    }

    @Test public void minuteMargin(){
        assertEquals(60250,ClockRefresh.delayUntilTick(120000));
        assertEquals(251,ClockRefresh.delayUntilTick(179999));
    }

    @Test(timeout=1000) public void invalidScreenCannotHangDecoder(){
        assertEquals(1,WallpaperSize.sampleSize(3840,2160,0,0));
        assertEquals(1<<30,WallpaperSize.sampleSize(Integer.MAX_VALUE,Integer.MAX_VALUE,1,1));
    }

    @Test public void reorderKeepsAllTiles(){
        List<String> keys=new ArrayList<>();
        for(int i=0;i<9;i++) keys.add("app"+i);
        for(int size=4;size<=7;size++) for(int mask=0;mask<512;mask++){
            Set<String> pinned=new HashSet<>();
            for(int i=0;i<9;i++) if((mask & (1<<i))!=0) pinned.add(keys.get(i));
            List<String> expected=new ArrayList<>(keys.subList(0,size));
            expected.retainAll(pinned);
            assertEquals(expected.size(),DockSlots.dockCount(keys,size,pinned));
            for(String key:keys) if(!expected.contains(key)) expected.add(key);
            assertEquals(expected,DockSlots.dockFirst(keys,size,pinned));
        }
    }

    @Test public void incompleteRowsMirrorAtEdges(){
        for(int c=4;c<=7;c++) for(int n=1;n<=21;n++) for(int i=0;i<n;i++){
            int first=i/c*c,last=Math.min(first+c,n)-1;
            for(boolean rtl:new boolean[]{false,true}){
                assertEquals(i==first,GridNavigation.atHorizontalEdge(i,n,c,rtl,!rtl));
                assertEquals(i==last,GridNavigation.atHorizontalEdge(i,n,c,rtl,rtl));
            }
        }
    }

    @Test public void dayLabelKeepsLocalizedDates(){
        assertEquals("today",LastOpened.dayLabel("Today","en"));
        assertEquals("yesterday",LastOpened.dayLabel("Yesterday","en"));
        assertEquals("Oct 12",LastOpened.dayLabel("Oct 12","en"));
        assertEquals("Heute",LastOpened.dayLabel("Heute","de"));
    }

    @Test public void defaultFestival(){
        assertEquals("",Config.festivalName(new JSONObject()));
    }

    @Test public void seasonalFallback() throws Exception {
        assertEquals("christmas",Config.festivalName(new JSONObject().put("seasonal_skin"," christmas ")));
    }

    @Test public void focusAccent(){
        assertEquals(-1,TileOptics.accent(0));
        assertEquals(0xffffaaaa,TileOptics.accent(0xffff0000));
        assertEquals(0xffaaffaa,TileOptics.accent(0xff00ff00));
    }

    @Test public void fluxHue(){
        assertEquals(355f,TileOptics.hue("com.google.android.youtube.tv",12,.8f,.9f),0);
        assertEquals(78f,TileOptics.hue("example",78,.8f,.9f),0);
        float fallback=TileOptics.hue("example",78,.1f,.9f);
        assertTrue(fallback>=0 && fallback<360);
        assertEquals(fallback,TileOptics.hue("example",170,.9f,.1f),0);
    }

    @Test public void labelSpace(){
        assertEquals(0f,TileOptics.markScale(0,20),0);
        for(int w:new int[]{1,40,320}) for(int h:new int[]{1,40,320}){
            float s=TileOptics.markScale(w,h);
            assertTrue(w*s<=168.001 && h*s<=80.001);
            assertTrue(w*s>=167.999 || h*s>=79.999);
        }
    }

    @Test public void splashProgress(){
        assertEquals(0f,TileOptics.smooth(-1),0);
        assertEquals(.5f,TileOptics.smooth(.5f),0);
        assertEquals(1f,TileOptics.smooth(2),0);
        for(int i=1;i<=100;i++) assertTrue(TileOptics.smooth(i/100f)>=TileOptics.smooth((i-1)/100f));
    }

    @Test public void lyricLineEndings(){
        for(String sep:new String[]{"\n","\r\n","\r"}){
            String lrc=String.join(sep,"[00:01]A","[00:02.30]B","[00:03.456]C");
            assertEquals(Map.of(1000L,"A",2300L,"B",3456L,"C"),TrackLyrics.parse(lrc,"test").lines);
        }
    }

    @Test public void multipleMarkers(){
        assertEquals(Map.of(60100L,"A",120120L,"A",180000L,"♪"),
            TrackLyrics.parse("[01:00.1][02:00:12]A\n[03:00]\n[ar:test]","test").lines);
    }
}
