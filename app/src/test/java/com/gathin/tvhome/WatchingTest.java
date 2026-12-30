package com.gathin.tvhome;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;
import com.gathin.tvhome.Dashboard.Feed;
import com.gathin.tvhome.Dashboard.Item;

public class WatchingTest {
    private static Item item(Feed f,String title,long time){
        Item row=new Item();
        row.pkg=f.pkg;
        row.title=title;
        row.uri="link";
        row.art="";
        row.sub="Movie";
        row.recent=time;
        return row;
    }
    @Test public void partialVideoCanLackDuration(){
        assertTrue(Feed.partial(1200,0));
        assertTrue(Feed.partial(1200,2400));
        assertFalse(Feed.partial(0,0));
        assertFalse(Feed.partial(2400,2400));
    }
    @Test public void noFakeItemsForEmptyApps(){
        Feed e=new Feed("com.euthopiar","Euthopiar");
        Feed y=new Feed("com.google.android.youtube.tv","YouTube");
        y.sharedRows=7;
        assertTrue(Feed.choose(Arrays.asList(e,y),"").rows().isEmpty());
        assertNotEquals(e.status(),y.status());
    }
    @Test public void mixedSourcesRetainOwnersAndOrder(){
        Feed a=new Feed("com.nuvio.tv","Nuvio");
        Feed b=new Feed("com.euthopiar","Euthopiar");
        Feed y=new Feed("com.google.android.youtube.tv","YouTube");
        assertTrue(b.recognized && y.recognized);
        a.previews.add(item(a,"Film",0));
        a.previews.add(item(a,"Film 2",0));
        b.previews.add(item(b,"Film",0));
        y.next.add(item(y,"Video",123));
        List<Item> rows=Feed.choose(Arrays.asList(a,b,y),"").rows();
        assertEquals(4,rows.size());
        assertEquals(y.pkg,rows.get(0).pkg);
        assertEquals(a.pkg,rows.get(1).pkg);
        assertEquals(b.pkg,rows.get(2).pkg);
        assertEquals("Film 2",rows.get(3).title);
    }
    @Test public void pinnedAndDuplicateRows(){
        Feed f=new Feed("app","App");
        f.previews.add(item(f,"Film",0));
        f.next.add(item(f,"Film",345));
        assertEquals(1,f.rows().size());
        assertSame(f,Feed.choose(Arrays.asList(f),"app"));
        assertNull(Feed.choose(Arrays.asList(f),"gone"));
    }
}
