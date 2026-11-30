package com.cheonghwan.viewer;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractor;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractMethod;
import java.io.*;
import java.util.*;
import java.util.zip.*;

final class OfficeReader {
    private static final int LIMIT = 24 * 1024 * 1024;
    static String read(File file, String ext) throws Exception {
        switch (ext) {
            case "hwp": return plain(TextExtractor.extract(HWPReader.fromFile(file.getAbsolutePath()), TextExtractMethod.InsertControlTextBetweenParagraphText));
            case "doc":
                try (InputStream in = new FileInputStream(file); HWPFDocument doc = new HWPFDocument(in); WordExtractor e = new WordExtractor(doc)) {
                    return plain(e.getText());
                }
            case "docx": case "hwpx": return zipped(file, ext.equals("docx"));
            default: throw new IOException("지원하지 않는 문서 형식입니다.");
        }
    }
    static String escape(String s) { return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;"); }
    private static String plain(String s) throws IOException {
        if (s == null || s.trim().isEmpty()) throw new IOException("읽을 수 있는 본문이 없습니다.");
        if (s.length() > LIMIT) throw new IOException("본문이 너무 큽니다.");
        return "<div class='plain'>"+escape(s.replace("\u0007", "\t").replace("\r\n","\n").replace('\r','\n'))+"</div>";
    }
    private static String zipped(File f, boolean word) throws Exception {
        StringBuilder out = new StringBuilder();
        try (ZipFile zip = new ZipFile(f)) {
            List<ZipEntry> parts = new ArrayList<>();
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement(); String n=e.getName();
                if(word ? n.equals("word/document.xml") : n.matches("(?i)Contents/section[0-9]+\\.xml")) parts.add(e);
            }
            parts.sort(Comparator.comparingInt(e -> { String n=e.getName().replaceAll("[^0-9]", ""); try{return Integer.parseInt(n);}catch(Exception ex){return 0;} }));
            if(parts.isEmpty()) throw new IOException("문서 본문을 찾을 수 없습니다.");
            long total=0;
            for(ZipEntry e:parts) {
                if(e.getSize()>LIMIT || (total+=Math.max(0,e.getSize()))>LIMIT) throw new IOException("본문이 너무 큽니다.");
                try(InputStream raw=zip.getInputStream(e)) { out.append(parse(new Bounded(raw), word)); }
                if(out.length()>LIMIT) throw new IOException("본문이 너무 큽니다.");
            }
        }
        if(out.toString().replaceAll("<[^>]+>", "").trim().isEmpty()) throw new IOException("읽을 수 있는 본문이 없습니다.");
        return out.toString();
    }
    private static String parse(InputStream in, boolean word) throws Exception {
        XmlPullParser p=Xml.newPullParser(); p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true); p.setInput(in,null);
        StringBuilder b=new StringBuilder(); int textDepth=-1; boolean bold=false, italic=false;
        for(int ev=p.nextToken();ev!=XmlPullParser.END_DOCUMENT;ev=p.nextToken()) {
            if(ev==XmlPullParser.DOCDECL) throw new IOException("외부 XML 선언은 지원하지 않습니다.");
            if(ev==XmlPullParser.START_TAG) {
                String n=p.getName();
                if(n.equals("p")) b.append("<div class='p'>");
                if(n.equals("tbl")) b.append("<table>");
                if(n.equals("tr")) b.append("<tr>");
                if(n.equals("tc")) b.append("<td>");
                if(word && n.equals("r")) {bold=false;italic=false;}
                if(word && n.equals("b")) bold=!"0".equals(p.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main","val"));
                if(word && n.equals("i")) italic=!"0".equals(p.getAttributeValue("http://schemas.openxmlformats.org/wordprocessingml/2006/main","val"));
                if(n.equals("t")) { textDepth=p.getDepth(); if(word){if(bold)b.append("<b>");if(italic)b.append("<i>");} }
                if(n.equals("tab")) b.append("&emsp;");
                if(n.equals("br")||n.equals("lineBreak")) b.append("<br>");
            } else if((ev==XmlPullParser.TEXT||ev==XmlPullParser.CDSECT||ev==XmlPullParser.ENTITY_REF)&&textDepth>=0&&p.getText()!=null) b.append(escape(p.getText()));
            else if(ev==XmlPullParser.END_TAG) {
                String n=p.getName();
                if(n.equals("t") && p.getDepth()==textDepth) {if(word){if(italic)b.append("</i>");if(bold)b.append("</b>");}textDepth=-1;}
                if(n.equals("p")) b.append("</div>");
                if(n.equals("tc")) b.append("</td>");
                if(n.equals("tr")) b.append("</tr>");
                if(n.equals("tbl")) b.append("</table>");
            }
            if(b.length()>LIMIT) throw new IOException("본문이 너무 큽니다.");
        }
        return b.toString();
    }
    private static class Bounded extends FilterInputStream {
        int remaining=LIMIT;
        Bounded(InputStream in){super(in);}
        public int read() throws IOException {if(remaining<=0)throw new IOException("XML 크기 제한");int n=super.read();if(n>=0)remaining--;return n;}
        public int read(byte[] b,int off,int len)throws IOException {if(remaining<=0)throw new IOException("XML 크기 제한");int n=super.read(b,off,Math.min(len,remaining));if(n>0)remaining-=n;return n;}
    }
}
