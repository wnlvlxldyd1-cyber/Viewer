package com.cheonghwan.viewer;
import org.junit.Test;
import static org.junit.Assert.*;
public class PdfGeometryTest {
    @Test public void portraitRetainsRatio(){PdfGeometry g=PdfGeometry.of(595,842,1080);assertEquals(1080,g.width);assertEquals(1528,g.height);}
    @Test public void landscapeRetainsRatio(){PdfGeometry g=PdfGeometry.of(842,595,1080);assertEquals(763,g.height);}
    @Test public void tallPageStaysWideWithBoundedMemory(){PdfGeometry g=PdfGeometry.of(100,1000,1080);assertEquals(1080,g.width);assertEquals(10800,g.height);assertTrue((long)g.bitmapWidth*g.bitmapHeight<=5000000);assertTrue(g.bitmapHeight>g.bitmapWidth);}
}
