package com.cheonghwan.viewer;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertTrue;

/** 한글(HWPX) 용지 방향: landscape 속성이 세로/가로를 정하고, 폭·높이는 늘 세로 기준으로 저장된다. */
public class HwpxPageTest {
    private static File hwpx(String pagePr) throws Exception {
        File f = File.createTempFile("page-", ".hwpx");
        String xml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<hs:sec xmlns:hs=\"http://www.hancom.co.kr/hwpml/2011/section\" xmlns:hp=\"http://www.hancom.co.kr/hwpml/2011/paragraph\">"
                + "<hp:p paraPrIDRef=\"0\" styleIDRef=\"0\"><hp:run charPrIDRef=\"0\">"
                + "<hp:secPr>" + pagePr + "</hp:secPr><hp:t>본문</hp:t></hp:run></hp:p></hs:sec>";
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) {
            z.putNextEntry(new ZipEntry("mimetype"));
            z.write("application/hwp+zip".getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
            z.putNextEntry(new ZipEntry("Contents/section0.xml"));
            z.write(xml.getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }
        return f;
    }

    private static String page(String landscape, String w, String h) {
        return "<hp:pagePr landscape=\"" + landscape + "\" width=\"" + w + "\" height=\"" + h + "\">"
                + "<hp:margin header=\"4251\" footer=\"4251\" gutter=\"0\" left=\"5669\" right=\"5669\" top=\"4251\" bottom=\"2834\"/>"
                + "</hp:pagePr>";
    }

    @Test
    public void narrowlyIsLandscape() throws Exception {
        String html = XmlDoc.render(hwpx(page("NARROWLY", "59528", "84188")), false);
        assertTrue(html, html.contains("data-w='1122.5'"));
        assertTrue(html, html.contains("data-h='793.7'"));
    }

    @Test
    public void widelyStaysPortrait() throws Exception {
        String html = XmlDoc.render(hwpx(page("WIDELY", "59528", "84188")), false);
        assertTrue(html, html.contains("data-w='793.7'"));
        assertTrue(html, html.contains("data-h='1122.5'"));
    }

    /** 일부 도구는 가로 용지를 이미 바꾼 폭·높이로 저장한다. 그래도 가로가 되도록 맞춘다. */
    @Test
    public void swappedLandscapeIsNormalised() throws Exception {
        String html = XmlDoc.render(hwpx(page("NARROWLY", "84188", "59528")), false);
        assertTrue(html, html.contains("data-w='1122.5'"));
        assertTrue(html, html.contains("data-h='793.7'"));
    }
}
