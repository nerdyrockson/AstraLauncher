package com.gathin.tvhome;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;

/** Static, resolution-independent background. Paths and shaders are made once. */
final class BlueWaves extends Drawable {
    private final ArrayList<Path> shapes=new ArrayList<>();
    private final ArrayList<Paint> paints=new ArrayList<>();
    private static final Shader.TileMode CLAMP=Shader.TileMode.CLAMP;
    private void layer(Path path, Shader shader,float stroke){
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.DITHER_FLAG);
        p.setShader(shader);
        if(stroke>0){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);}
        paints.add(p);shapes.add(path);
    }
    private void glow(float x,float y,float radius,int color){
        layer(null,new RadialGradient(x,y,radius,color,color&0xffffff,CLAMP),0);
    }
    private void wave(float start,int[] colors,float y0,float y1,int light,float... points){
        Path line=new Path();line.moveTo(-2,start);
        for(int i=0;i<points.length;i+=6)line.cubicTo(points[i],points[i+1],points[i+2],points[i+3],points[i+4],points[i+5]);
        Path body=new Path(line);body.lineTo(962,542);body.lineTo(-2,542);body.close();
        layer(body,new LinearGradient(0,y0,0,y1,colors,null,CLAMP),0);
        layer(line,new LinearGradient(0,0,960,0,new int[]{light,0x24ffffff,light},null,CLAMP),0.85f);
    }
    static final String WHITE="builtin:white";
    static final String[] KEYS={WHITE,"none","builtin:tide","builtin:orchid","builtin:ember","builtin:graphite"};
    static final String[] NAMES={"White waves","Blue waves (default)","Aurora tide","Orchid dusk","Amber sunset","Graphite silk"};
    static int index(String value){
        if(value==null)return 1;
        for(int i=0;i<KEYS.length;i++)if(KEYS[i].equals(value))return i;
        return -1;
    }
    static String label(String value){
        int i=index(value);
        return i<0?value:NAMES[i];
    }
    static boolean white(android.content.Context ctx){
        return WHITE.equals(ctx.getSharedPreferences(Config.SETTINGS_NAME,0).getString(Config.WALLPAPER_CHOICE_KEY,null));
    }
    final boolean light;
    BlueWaves(android.content.Context ctx){
        this(index(ctx.getSharedPreferences(Config.SETTINGS_NAME,0).getString(Config.WALLPAPER_CHOICE_KEY,null)));
    }
    final int variant;
    BlueWaves(int choice){
        variant=choice<0?1:choice;
        light=variant==0;
        if(variant>=2){silk(variant-2);return;}
        if(light){
            layer(null,new LinearGradient(0,0,180,540,new int[]{0xffffffff,0xffedf2f8,0xffbdcadb,0xfff6f9ff},new float[]{0,.32f,.68f,1},CLAMP),0);
            glow(760,125,280,0xeaffffff);
            wave(166,new int[]{0xffffffff,0xffd0dbe8,0xff9aaac0},164,405,0xffffffff,
                150,182,193,342,350,330,490,320,546,203,734,260,850,296,895,255,962,201);
            wave(257,new int[]{0xe6ffffff,0xb0e9eff7,0xa3a5b6cd},238,418,0xfaffffff,
                161,197,245,331,377,340,540,351,569,227,731,268,848,298,887,306,962,250);
            wave(293,new int[]{0xffffffff,0xffe6edf6,0xff9baec5},283,495,0xffffffff,
                136,263,211,313,327,374,459,444,607,316,744,326,831,330,919,344,962,303);
            wave(394,new int[]{0xbffffffF,0xffc7d4e4,0xfff7faff},379,535,0xffffffff,
                86,498,220,475,345,442,508,399,600,399,721,444,846,491,912,441,962,410);
            wave(472,new int[]{0xffffffff,0xfff0f4fa,0xffccd7e5},462,558,0xffffffff,
                188,598,337,410,514,462,655,503,750,506,856,469,904,452,943,480,962,470);
            glow(112,510,184,0x88ffffff);
            return;
        }
        layer(null,new LinearGradient(0,0,0,540,new int[]{0xff031537,0xff071b4e,0xff152d84,0xff345bdf,0xff16288d},new float[]{0,.32f,.59f,.83f,1},CLAMP),0);
        glow(365,270,440,0x60292787);
        glow(965,278,275,0x804377ff);
        wave(174,new int[]{0xff688bff,0xff264acf,0xff162076,0xff3049ba},170,448,0x779dbaff,
            130,189,190,374,371,341,555,308,618,245,772,289,890,319,927,252,962,225);
        wave(264,new int[]{0x905986ff,0x9a6685ff,0x953439b5},245,426,0xa0bddfff,
            115,230,222,230,319,306,455,413,627,215,762,283,869,337,916,270,962,248);
        wave(286,new int[]{0x6bb1d7ff,0xb8699fff,0x99394fc6},268,459,0x99aadaff,
            122,280,189,316,332,334,469,353,506,220,671,267,792,302,882,346,962,257);
        glow(930,350,196,0xb276e2ff);
        wave(296,new int[]{0xff6ba5ff,0xff4872f5,0xff1837be},286,530,0x8bc4eaff,
            122,285,197,288,306,365,442,461,587,320,744,326,831,330,919,344,962,314);
        wave(391,new int[]{0x80618fff,0xff3564ef,0xff122db3},364,540,0x858ebaff,
            86,498,220,475,345,442,508,399,600,399,721,444,846,491,912,441,962,410);
        wave(472,new int[]{0xff89bdff,0xff416ff5,0xff1941cd},463,552,0xa7cfefff,
            188,598,337,410,514,462,655,503,750,506,856,469,904,452,943,480,962,470);
        glow(70,520,188,0x544999ff);
    }
    // Sky, horizon, shadow, lit edge, body, reflected light and deep water.
    private static final int[][] INKS={
        {0xff04172c,0xff086069,0xff03203a,0xff81ffdf,0xff079f9c,0xff58c1ff,0xff083875},
        {0xff160e39,0xff522d8a,0xff24144d,0xffffb3ec,0xffa75de3,0xff9aa8ff,0xff432489},
        {0xff260f29,0xff9a404b,0xff411531,0xffffdc9e,0xfff67d4e,0xffff94ab,0xff852942},
        {0xff070b12,0xff354254,0xff101521,0xffcedce9,0xff627489,0xff91a9c5,0xff222c39}
    };
    static int accent(android.content.Context ctx){
        int i=index(ctx.getSharedPreferences(Config.SETTINGS_NAME,0).getString(Config.WALLPAPER_CHOICE_KEY,null));
        if(i==1)return 0xff5494ff;
        if(i==0)return 0xffa6bbd1;
        if(i<0)return 0xffa7afbd;
        return INKS[i-2][4];
    }
    private void silk(int style){
        int[] a=INKS[style];
        layer(null,new LinearGradient(0,0,85,470,new int[]{a[0],a[1],a[2]},new float[]{0,.61f,1},CLAMP),0);
        glow(style%2==0?700:260,283,310,(a[3]&0xffffff)|0x53_000000);
        for(int n=0;n<6;n++){
            float mid=213+n*53;
            Path rim=new Path();
            for(int x=-4;x<=964;x+=4){
                double t=x/960.0, phase=style*1.77+n*.61;
                float y=mid+(float)((56-4*n)*Math.sin(t*(5.6+style*.83)+phase)
                    + (20+style*2)*Math.sin(t*10.4-phase*.6)
                    + (style%2==0?1:-1)*(t-.5)*(n<3?95:48));
                if(x==-4)rim.moveTo(x,y);else rim.lineTo(x,y);
            }
            Path body=new Path(rim);body.lineTo(964,620);body.lineTo(-4,620);body.close();
            int shine=n%2==0?a[3]:a[5];
            layer(body,new LinearGradient(0,mid-66,0,mid+100,
                new int[]{shine,n%2==0?a[4]:a[6],a[2]},new float[]{0,.46f,1},CLAMP),0);
            layer(body,new LinearGradient(0,0,960,0,new int[]{0x00132034,0x65102036,0x00132034},null,CLAMP),0);
            layer(rim,new LinearGradient(0,0,960,0,new int[]{0x98ffffff,0x21ffffff,0xbaffffff},null,CLAMP),1.1f);
        }
        glow(style%2==0?127:872,475,222,(a[3]&0xffffff)|0x50_000000);
    }
    Bitmap preview(){
        Bitmap thumb=Bitmap.createBitmap(128,72,Bitmap.Config.ARGB_8888);
        paintWaves(new Canvas(thumb));
        return thumb;
    }
    private static Bitmap wallpaper;
    private static int cachedVariant;
    private static final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
    @Override public void draw(Canvas c){
        if(wallpaper==null || cachedVariant!=variant){
            cachedVariant=variant;
            Bitmap bitmap=Bitmap.createBitmap(1280,720,Bitmap.Config.ARGB_8888);
            paintWaves(new Canvas(bitmap));
            wallpaper=bitmap;
        }
        c.drawBitmap(wallpaper,null,getBounds(),filter);
    }
    private void paintWaves(Canvas c){
        c.save();c.scale(c.getWidth()/960f,c.getHeight()/540f);
        for(int i=0;i<paints.size();i++){
            if(shapes.get(i)==null)c.drawRect(0,0,960,540,paints.get(i));
            else c.drawPath(shapes.get(i),paints.get(i));
        }
        c.restore();
    }
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
    @Override public void setAlpha(int a){}
    @Override public void setColorFilter(ColorFilter f){}
}
