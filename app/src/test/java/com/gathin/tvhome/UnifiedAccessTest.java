package com.gathin.tvhome;

import java.io.File;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import static org.junit.Assert.*;

public class UnifiedAccessTest {
    @Test public void onlyHomeServiceRequestsAccessibility() throws Exception {
        NodeList services=DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(new File("src/main/AndroidManifest.xml")).getElementsByTagName("service");
        int found=0;
        for(int i=0;i<services.getLength();i++){
            Element service=(Element)services.item(i);
            if(!"android.permission.BIND_ACCESSIBILITY_SERVICE".equals(service.getAttribute("android:permission")))continue;
            assertEquals(".HomeKeyService",service.getAttribute("android:name"));
            found++;
        }
        assertEquals(1,found);
    }
}
