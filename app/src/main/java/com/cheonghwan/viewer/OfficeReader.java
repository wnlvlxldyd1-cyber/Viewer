package com.cheonghwan.viewer;

import android.util.Xml;
import org.xmlpull.v1.XmlPullParser;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.usermodel.*;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractor;
import kr.dogfoot.hwplib.tool.textextractor.TextExtractMethod;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.ext.gfm.tables.TablesExtension;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.zip.*;

final class OfficeReader {
    static final int LIMIT=24*1024*1024;
    static final String BREAK="<div class='pagebreak'></div>";
    static String read(File f,String ext)throws Exception{
        switch(ext){
            case "txt": return plain(decode(f));
            case "md": case "markdown":
                String src=decode(f);
                List<org.commonmark.Extension> extensions=Collections.singletonList(TablesExtension.create());
                String rendered=HtmlRenderer.builder().extensions(extensions).escapeHtml(true).sanitizeUrls(true).build().render(Parser.builder().extensions(extensions).build().parse(src));
                if(rendered.length()>LIMIT)throw new IOException(L.t("본문이 너무 큽니다."));
                return rendered;
            case "doc": try(InputStream in=new FileInputStream(f); HWPFDocument doc=new HWPFDocument(in)){return wordBinary(doc);}
            case "hwp": try{return HwpView.render(f);}catch(Exception|LinkageError e){return hwpBinary(f);}
            case "docx": case "hwpx": try{return XmlDoc.render(f,ext.equals("docx"));}catch(Exception|LinkageError e){return zipped(f,ext.equals("docx"));}
            default: throw new IOException(L.t("지원하지 않는 문서 형식입니다."));
        }
    }
    static String escape(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
    static String plain(String s){return "<div class='plain'>"+escape(s==null?"":s).replace("\f",BREAK)+"</div>";}
    static String decode(File f)throws IOException{
        if(f.length()>LIMIT)throw new IOException(L.t("텍스트 파일이 너무 큽니다."));
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=new FileInputStream(f)){byte[] b=new byte[8192];for(int n;(n=in.read(b))!=-1;){out.write(b,0,n);if(out.size()>LIMIT)throw new IOException(L.t("텍스트 파일이 너무 큽니다."));}}
        byte[] b=out.toByteArray();
        if(b.length>=2&&((b[0]==(byte)0xff&&b[1]==(byte)0xfe)||(b[0]==(byte)0xfe&&b[1]==(byte)0xff)))return new String(b,StandardCharsets.UTF_16);
        try{return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString().replaceFirst("^\uFEFF","");}
        catch(CharacterCodingException e){return new String(b,Charset.forName("MS949"));}
    }
    /** 텍스트 파일의 원래 인코딩: UTF-16LE·UTF-16BE(BOM), UTF-8(BOM 여부), 그 밖에는 MS949 */
    static String charsetOf(File f)throws IOException{
        byte[] b;try(InputStream in=new FileInputStream(f)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];for(int n;(n=in.read(buf))!=-1;){out.write(buf,0,n);if(out.size()>LIMIT)break;}b=out.toByteArray();}
        if(b.length>=2&&b[0]==(byte)0xff&&b[1]==(byte)0xfe)return "UTF-16LE-BOM";
        if(b.length>=2&&b[0]==(byte)0xfe&&b[1]==(byte)0xff)return "UTF-16BE-BOM";
        boolean bom=b.length>=3&&b[0]==(byte)0xef&&b[1]==(byte)0xbb&&b[2]==(byte)0xbf;
        try{StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b));return bom?"UTF-8-BOM":"UTF-8";}
        catch(CharacterCodingException e){return "MS949";}
    }
    static void writeText(String text,String charset,OutputStream out)throws IOException{
        switch(charset){
            case "UTF-16LE-BOM":out.write(new byte[]{(byte)0xff,(byte)0xfe});out.write(text.getBytes(StandardCharsets.UTF_16LE));break;
            case "UTF-16BE-BOM":out.write(new byte[]{(byte)0xfe,(byte)0xff});out.write(text.getBytes(StandardCharsets.UTF_16BE));break;
            case "UTF-8-BOM":out.write(new byte[]{(byte)0xef,(byte)0xbb,(byte)0xbf});out.write(text.getBytes(StandardCharsets.UTF_8));break;
            case "MS949":out.write(text.getBytes(Charset.forName("MS949")));break;
            default:out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
    static String size(double pt){return pt>=3&&pt<=160?"font-size:calc("+String.format(Locale.US,"%.2f",pt)+"pt * var(--scale));":"";}
    static String color(String s){return s!=null&&s.matches("#?[0-9a-fA-F]{6}")?"color:#"+s.replace("#","")+";":"";}
    static double number(String s,double fallback){try{return Double.parseDouble(s);}catch(Exception e){return fallback;}}
    static String align(String s){s=s==null?"":s.toLowerCase(Locale.ROOT);return Arrays.asList("left","right","center","justify").contains(s)?"text-align:"+s+";":s.equals("both")?"text-align:justify;":"";}
    static String span(String css,String body){return "<span style='"+css+"'>"+body+"</span>";}
    static String wordBinary(HWPFDocument d)throws IOException{
        Range r=d.getRange();StringBuilder b=new StringBuilder();
        for(int i=0;i<r.numParagraphs();i++){
            Paragraph p=r.getParagraph(i);
            if(p.isInTable()){
                Table table=r.getTable(p);b.append("<table>");
                for(int row=0;row<table.numRows();row++){TableRow tr=table.getRow(row);b.append("<tr>");for(int cell=0;cell<tr.numCells();cell++){TableCell tc=tr.getCell(cell);b.append("<td>");for(int j=0;j<tc.numParagraphs();j++)b.append(wordParagraph(tc.getParagraph(j)));b.append("</td>");}b.append("</tr>");}b.append("</table>");
                while(i+1<r.numParagraphs()&&r.getParagraph(i+1).getStartOffset()<table.getEndOffset())i++;
            }else b.append(wordParagraph(p));
            if(b.length()>LIMIT)throw new IOException(L.t("본문이 너무 큽니다."));
        }return b.toString();
    }
    static String wordParagraph(Paragraph p){
        StringBuilder b=new StringBuilder("<div class='p'>");
        for(int i=0;i<p.numCharacterRuns();i++){CharacterRun r=p.getCharacterRun(i);String css=size(r.getFontSize()/2.0)+(r.isBold()?"font-weight:bold;":"")+(r.isItalic()?"font-style:italic;":"");String t=r.text().replace("\u0007","").replace("\r","").replace("\u000b","\n");b.append(span(css,escape(t).replace("\f",BREAK).replace("\n","<br>")));}
        return b.append("</div>").toString();
    }
    // Reflection isolates optional hwplib API differences; original text extractor remains the fallback.
    static Object call(Object o,String method,Object... args){if(o==null)return null;try{for(java.lang.reflect.Method m:o.getClass().getMethods())if(m.getName().equals(method)&&m.getParameterTypes().length==args.length){try{return m.invoke(o,args);}catch(IllegalArgumentException ignored){}}}catch(Exception ignored){}return null;}
    static List<?> list(Object o){if(o instanceof List)return (List<?>)o;if(o instanceof Object[])return Arrays.asList((Object[])o);return Collections.emptyList();}
    static int integer(Object o,int fallback){return o instanceof Number?((Number)o).intValue():fallback;}
    static boolean yes(Object o){return Boolean.TRUE.equals(o);}
    /** HwpView를 쓸 수 없을 때의 본문. 용지 정보도 리플렉션으로 읽어 가로 · 세로를 맞춘다 */
    static String hwpPage(Object h){
        try{
            for(Object sec:list(call(call(h,"getBodyText"),"getSectionList"))){
                for(Object p:list(call(sec,"getParagraphs"))){
                    for(Object c:list(call(p,"getControlList"))){
                        Object def=call(c,"getPageDef");if(def==null)continue;
                        double w=number(String.valueOf(call(def,"getPaperWidth")),0),ht=number(String.valueOf(call(def,"getPaperHeight")),0);
                        if(w<=0||ht<=0)continue;
                        Object dir=call(call(def,"getProperty"),"getPaperDirection");
                        boolean land=dir!=null&&String.valueOf(dir).equalsIgnoreCase("Landscape");
                        if(land==(w<ht)){double t=w;w=ht;ht=t;}
                        double l=number(String.valueOf(call(def,"getLeftMargin")),0)+number(String.valueOf(call(def,"getGutterMargin")),0),r=number(String.valueOf(call(def,"getRightMargin")),0),t=number(String.valueOf(call(def,"getTopMargin")),0),bm=number(String.valueOf(call(def,"getBottomMargin")),0),hh=number(String.valueOf(call(def,"getHeaderMargin")),0),fh=number(String.valueOf(call(def,"getFooterMargin")),0);
                        return " data-w='"+px(w)+"' data-h='"+px(ht)+"' data-t='"+px(t+hh)+"' data-b='"+px(bm+fh)+"' data-l='"+px(l)+"' data-r='"+px(r)+"' data-ht='"+px(t)+"' data-hh='"+px(hh)+"' data-fb='"+px(bm)+"' data-fh='"+px(fh)+"'";
                    }
                }
            }
        }catch(Exception|LinkageError ignored){}
        return "";
    }
    static String px(double v){return String.format(Locale.US,"%.1f",v/75.0);}
    static String hwpBinary(File f)throws Exception{
        Object h=HWPReader.fromFile(f.getAbsolutePath());List<?> sections=list(call(call(h,"getBodyText"),"getSectionList"));List<?> styles=list(call(call(h,"getDocInfo"),"getCharShapeList"));StringBuilder b=new StringBuilder();
        for(Object sec:sections){if(b.length()>0&&!b.toString().endsWith(BREAK))b.append(BREAK);for(Object p:list(call(sec,"getParagraphs")))b.append(hwpParagraph(p,styles,0));if(b.length()>LIMIT)throw new IOException(L.t("본문이 너무 큽니다."));}
        if(b.length()==0||b.toString().replaceAll("<[^>]+>","").trim().isEmpty())return plain(TextExtractor.extract(HWPReader.fromFile(f.getAbsolutePath()),TextExtractMethod.InsertControlTextBetweenParagraphText));
        return "<div id='docpage' hidden data-kind='hwp' data-editable='0' data-folio='0'"+hwpPage(h)+"></div>"+b;
        return b.toString();
    }
    static String hwpParagraph(Object p,List<?> styles,int depth){
        if(depth>12)return "";StringBuilder b=new StringBuilder();Object div=call(call(p,"getHeader"),"getDivideSort");if(depth==0&&(yes(call(div,"isDividePage"))||yes(call(div,"isDivideSection"))))b.append(BREAK);
        b.append("<div class='p'>");List<?> chars=list(call(call(p,"getText"),"getCharList"));List<?> shapes=list(call(call(p,"getCharShape"),"getPositonShapeIdPairList"));List<?> ctrls=list(call(p,"getControlList"));int offset=0,si=0,ci=0,active=-1;StringBuilder run=new StringBuilder();
        for(Object ch:chars){while(si<shapes.size()&&integer(call(shapes.get(si),"getPosition"),Integer.MAX_VALUE)<=offset){int next=integer(call(shapes.get(si++),"getShapeId"),-1);if(next!=active){b.append(hwpRun(run,styles,active));active=next;}}int code=integer(call(ch,"getCode"),0);Object type=call(ch,"getType");String typ=String.valueOf(type);
            if(typ.equals("Normal")&&code>31)run.append((char)code);else if(code==9)run.append('\t');else if(code==10)run.append('\n');else if(typ.equals("ControlExtend")&&ci<ctrls.size()){b.append(hwpRun(run,styles,active));Object c=ctrls.get(ci++);List<?> rows=list(call(c,"getRowList"));if(!rows.isEmpty()){b.append("<table>");for(Object row:rows){b.append("<tr>");for(Object cell:list(call(row,"getCellList"))){Object header=call(cell,"getListHeader");int cs=Math.max(1,Math.min(100,integer(call(header,"getColSpan"),1))),rs=Math.max(1,Math.min(100,integer(call(header,"getRowSpan"),1)));double cw=integer(call(header,"getWidth"),0)/100.0; b.append("<td colspan='"+cs+"' rowspan='"+rs+"' style='"+(cw>0&&cw<2000?"width:"+cw+"pt;":"")+"'>");Object paragraphs=call(cell,"getParagraphList");for(Object cp:list(call(paragraphs,"getParagraphs")))b.append(hwpParagraph(cp,styles,depth+1));b.append("</td>");}b.append("</tr>");}b.append("</table>");}}
            offset+=Math.max(1,integer(call(ch,"getCharSize"),1));}
        b.append(hwpRun(run,styles,active));if(chars.isEmpty()){Object t=call(p,"getNormalString");if(t instanceof String)b.append(escape((String)t));}return b.append("</div>").toString();
    }
    static String hwpRun(StringBuilder r,List<?> styles,int id){if(r.length()==0)return "";Object s=id>=0&&id<styles.size()?styles.get(id):null;Object prop=call(s,"getProperty");String css=size(integer(call(s,"getBaseSize"),0)/100.0)+(yes(call(prop,"isBold"))?"font-weight:bold;":"")+(yes(call(prop,"isItalic"))?"font-style:italic;":"");String text=escape(r.toString()).replace("\n","<br>");r.setLength(0);return span(css,text);}
    static final class N{
        final String name;final Map<String,String> a=new HashMap<>();final List<N> kids=new ArrayList<>();StringBuilder text=new StringBuilder();
        N(String n){name=n;}String attr(String k){return a.getOrDefault(k,"");}
        N child(String n){for(N c:kids)if(c.name.equals(n))return c;return new N("");}
        List<N> all(String n){List<N> out=new ArrayList<>();for(N c:kids){if(c.name.equals(n))out.add(c);out.addAll(c.all(n));}return out;}
    }
    static N xml(ZipFile z,ZipEntry e)throws Exception{
        if(e==null)return new N("");if(e.getSize()>LIMIT)throw new IOException(L.t("XML 크기 제한"));
        XmlPullParser p=Xml.newPullParser();p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES,true);N root=new N("root");Deque<N> stack=new ArrayDeque<>();stack.push(root);int count=0;
        try(InputStream raw=z.getInputStream(e);InputStream in=new Bounded(raw)){p.setInput(in,null);for(int ev=p.nextToken();ev!=XmlPullParser.END_DOCUMENT;ev=p.nextToken()){if(ev==XmlPullParser.DOCDECL)throw new IOException(L.t("DTD 미지원"));if(ev==XmlPullParser.START_TAG){if(stack.size()>100||++count>300000)throw new IOException(L.t("복잡한 XML 문서"));N n=new N(p.getName());for(int i=0;i<p.getAttributeCount();i++)n.a.put(p.getAttributeName(i),p.getAttributeValue(i));stack.peek().kids.add(n);stack.push(n);}else if(ev==XmlPullParser.END_TAG)stack.pop();else if((ev==XmlPullParser.TEXT||ev==XmlPullParser.CDSECT||ev==XmlPullParser.ENTITY_REF)&&p.getText()!=null)stack.peek().text.append(p.getText());}}return root;
    }
    static String zipped(File f,boolean word)throws Exception{
        StringBuilder b=new StringBuilder();try(ZipFile z=new ZipFile(f)){Map<String,N> styles=new HashMap<>(),paras=new HashMap<>();N header=xml(z,z.getEntry(word?"word/styles.xml":"Contents/header.xml"));
            for(N n:header.all(word?"style":"charPr"))styles.put(n.attr(word?"styleId":"id"),n);
            if(!word)for(N n:header.all("paraPr"))paras.put(n.attr("id"),n);
            List<ZipEntry> parts=new ArrayList<>();Enumeration<? extends ZipEntry> es=z.entries();while(es.hasMoreElements()){ZipEntry e=es.nextElement();if(word?e.getName().equals("word/document.xml"):e.getName().matches("(?i)Contents/section[0-9]+\\.xml"))parts.add(e);}
            parts.sort(Comparator.comparingInt(e->(int)number(e.getName().replaceAll("[^0-9]",""),0)));if(parts.isEmpty())throw new IOException(L.t("문서 본문을 찾을 수 없습니다."));long sum=0;for(ZipEntry e:parts){if((sum+=Math.max(0,e.getSize()))>LIMIT)throw new IOException(L.t("XML 크기 제한"));if(b.length()>0)b.append(BREAK);b.append(render(xml(z,e),word,styles,paras,false));if(b.length()>LIMIT)throw new IOException(L.t("본문이 너무 큽니다."));}
        }return b.toString();
    }
    static boolean on(N n){return !n.name.isEmpty()&&!Arrays.asList("0","false","off").contains(n.attr("val"));}
    static String wordStyle(N p){return size(number(p.child("sz").attr("val"),0)/2)+(on(p.child("b"))?"font-weight:bold;":"")+(on(p.child("i"))?"font-style:italic;":"")+(on(p.child("u"))&&!p.child("u").attr("val").equals("none")?"text-decoration:underline;":"")+color(p.child("color").attr("val"));}
    static String render(N n,boolean word,Map<String,N> styles,Map<String,N> paras,boolean inTable){
        String k=n.name;StringBuilder b=new StringBuilder();String css="";
        if(k.equals("p")){N pr=n.child("pPr"),st=styles.get(pr.child("pStyle").attr("val"));if(word){css=align(pr.child("jc").attr("val"));if(st!=null)css+=wordStyle(st.child("rPr"))+align(st.child("pPr").child("jc").attr("val"));if(!inTable&&(on(pr.child("pageBreakBefore"))||(st!=null&&on(st.child("pPr").child("pageBreakBefore")))))b.append(BREAK);}
            else{N pp=paras.get(n.attr("paraPrIDRef"));if(pp!=null)css=align(pp.child("align").attr("horizontal"));if(!inTable&&n.attr("pageBreak").equals("1"))b.append(BREAK);}b.append("<div class='p' style='"+css+"'>");}
        else if(k.equals("r")||k.equals("run")){if(word){N pr=n.child("rPr");N st=styles.get(pr.child("rStyle").attr("val"));css=(st==null?"":wordStyle(st.child("rPr")))+wordStyle(pr);}else{N st=styles.get(n.attr("charPrIDRef"));if(st!=null)css=size(number(st.attr("height"),0)/100)+color(st.attr("textColor"))+(!st.child("bold").name.isEmpty()?"font-weight:bold;":"")+(!st.child("italic").name.isEmpty()?"font-style:italic;":"");}b.append("<span style='"+css+"'>");}
        else if(k.equals("tbl"))b.append("<table>");
        else if(k.equals("tr"))b.append("<tr>");
        else if(k.equals("tc")){N c=n.child("cellSpan");int cs=(int)Math.max(1,Math.min(100,number(word?n.child("tcPr").child("gridSpan").attr("val"):c.attr("colSpan"),1)));int rs=(int)Math.max(1,Math.min(100,number(c.attr("rowSpan"),1)));double cw=word?number(n.child("tcPr").child("tcW").attr("w"),0)/20:number(n.child("cellSz").attr("width"),0)/100; b.append("<td colspan='"+cs+"' rowspan='"+rs+"' style='"+(cw>0&&cw<2000?"width:"+cw+"pt;":"")+"'>");}
        else if(k.equals("t"))b.append(escape(n.text.toString()));
        else if(k.equals("tab"))return "&emsp;";
        else if(k.equals("lastRenderedPageBreak")||k.equals("pageBreak")||(k.equals("br")&&n.attr("type").equals("page")))return inTable?"<br>":BREAK;
        else if(k.equals("br")||k.equals("lineBreak"))return "<br>";
        else if(Arrays.asList("pPr","rPr","tcPr","tblPr","trPr","secPr","cellSpan","cellAddr","cellSz","linesegarray","drawing","pic").contains(k))return "";
        for(N c:n.kids)b.append(render(c,word,styles,paras,inTable||k.equals("tbl")));
        switch(k){case "p": b.append("</div>");if(word&&!inTable){N sp=n.child("pPr").child("sectPr");if(!sp.name.isEmpty()&&!sp.child("type").attr("val").equals("continuous"))b.append(BREAK);}break;case "r":case "run":b.append("</span>");break;case "tbl":b.append("</table>");break;case "tr":b.append("</tr>");break;case "tc":b.append("</td>");break;}
        return b.toString();
    }
    static final class Bounded extends FilterInputStream{int left=LIMIT;Bounded(InputStream in){super(in);}public int read()throws IOException{if(left<=0)throw new IOException(L.t("XML 크기 제한"));int n=super.read();if(n>=0)left--;return n;}public int read(byte[] b,int o,int l)throws IOException{if(left<=0)throw new IOException(L.t("XML 크기 제한"));int n=super.read(b,o,Math.min(l,left));if(n>0)left-=n;return n;}}
}
