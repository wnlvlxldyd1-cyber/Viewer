package com.cheonghwan.viewer;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.SAXParser;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * 한글(HWPX)·워드(DOCX)를 원본 쪽 모양에 가깝게 그리고, 문단 글자를 고쳐 다시 저장한다.
 * 편집 키: x{본문 파트 번호}.{파트 안 p 요소의 앞순서 번호}
 */
final class XmlDoc {
    static final long IMAGE_BUDGET=16L*1024*1024;
    static final Set<String> LOCKED=new HashSet<>(Arrays.asList("tbl","pic","drawing","object","pict","txbxContent","equation","rect","ellipse","arc","polygon","curve","connectLine","textart","ole","container","video","chart","footNote","endNote","footnote","endnote","fieldBegin","fieldEnd","fldChar","fldSimple","hyperlink","instrText","AlternateContent","header","footer","subList","compose","dutmal","ins","del","sdt","smartTag","footnoteReference","endnoteReference","commentReference","object"));

    // ───────────── XML 트리 (텍스트 순서를 지키는 간단한 노드) ─────────────
    static final class X{
        final String name;final Map<String,String> a=new HashMap<>();final List<X> kids=new ArrayList<>();final String text;X parent;int pi=-1;
        static final X NONE=new X("",null);
        X(String n,String t){name=n;text=t;}
        boolean exists(){return !name.isEmpty();}
        String attr(String k){String v=a.get(k);return v==null?"":v;}
        X child(String n){for(X c:kids)if(c.name.equals(n))return c;return NONE;}
        X find(String n){for(X c:kids){if(c.name.equals(n))return c;X f=c.find(n);if(f.exists())return f;}return NONE;}
        List<X> all(String n){List<X> out=new ArrayList<>();for(X c:kids){if(c.name.equals(n))out.add(c);out.addAll(c.all(n));}return out;}
        boolean has(Set<String> names){for(X c:kids){if(names.contains(c.name)||c.has(names))return true;}return false;}
        String plain(){if(text!=null)return text;StringBuilder b=new StringBuilder();for(X c:kids)b.append(c.plain());return b.toString();}
    }
    static X parse(ZipFile z,String name)throws Exception{ZipEntry e=z.getEntry(name);return e==null?X.NONE:parse(z,e);}
    static X parse(ZipFile z,ZipEntry e)throws Exception{
        if(e.getSize()>OfficeReader.LIMIT)throw new IOException(L.t("XML 크기 제한"));
        SAXParserFactory f=SAXParserFactory.newInstance();f.setNamespaceAware(true);
        try{f.setFeature("http://xml.org/sax/features/external-general-entities",false);}catch(Exception ignored){}
        try{f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);}catch(Exception ignored){}
        SAXParser p=f.newSAXParser();X root=new X("root",null);
        DefaultHandler h=new DefaultHandler(){
            X cur=root;int count=0,depth=0;
            @Override public void startElement(String uri,String local,String q,Attributes at)throws SAXException{
                if(++count>400000||++depth>120)throw new SAXException(L.t("복잡한 XML 문서"));
                String ln=local==null||local.isEmpty()?(q.contains(":")?q.substring(q.indexOf(':')+1):q):local;
                X n=new X(ln,null);n.parent=cur;
                for(int i=0;i<at.getLength();i++){String k=at.getLocalName(i);if(k==null||k.isEmpty())k=at.getQName(i);n.a.put(at.getQName(i),at.getValue(i));n.a.putIfAbsent(k,at.getValue(i));}
                cur.kids.add(n);cur=n;
            }
            @Override public void endElement(String uri,String local,String q){cur=cur.parent==null?root:cur.parent;depth--;}
            @Override public void characters(char[] ch,int s,int l){if(l<=0)return;int last=cur.kids.size()-1;X t=new X("#text",new String(ch,s,l));t.parent=cur;if(last>=0&&cur.kids.get(last).text!=null){X prev=cur.kids.remove(last);t=new X("#text",prev.text+t.text);t.parent=cur;}cur.kids.add(t);}
            @Override public InputSource resolveEntity(String publicId,String systemId){return new InputSource(new StringReader(""));}
        };
        try(InputStream raw=z.getInputStream(e);InputStream in=new OfficeReader.Bounded(raw)){p.parse(in,h);}
        return root;
    }
    private static final class InputSource extends org.xml.sax.InputSource{InputSource(Reader r){super(r);}}
    static void number(X root){int[] n={0};walkNumber(root,n);}
    private static void walkNumber(X x,int[] n){for(X c:x.kids){if(c.name.equals("p"))c.pi=n[0]++;walkNumber(c,n);}}

    // ───────────── 그리기 ─────────────
    private final ZipFile z;private final boolean word;
    private final Map<String,X> charPr=new HashMap<>(),paraPr=new HashMap<>(),styles=new HashMap<>(),borderFill=new HashMap<>();
    private final Map<String,String> fonts=new HashMap<>(),bins=new HashMap<>(),rels=new HashMap<>();
    private X docDefaults=X.NONE;private int headings=0;private long imageBytes=0;private int part=0;private boolean pageNumbers=false,multiColumn=false;private int lastY=-1,savedBreaks=0,midBreaks=0;private String header="",footer="";

    private XmlDoc(ZipFile z,boolean word){this.z=z;this.word=word;}

    static String render(File f,boolean word)throws Exception{try(ZipFile z=new ZipFile(f)){return new XmlDoc(z,word).build();}}

    static List<String> parts(ZipFile z,boolean word){
        List<String> out=new ArrayList<>();
        if(word){if(z.getEntry("word/document.xml")!=null)out.add("word/document.xml");return out;}
        Enumeration<? extends ZipEntry> es=z.entries();while(es.hasMoreElements()){String n=es.nextElement().getName();if(n.matches("(?i)Contents/section[0-9]+\\.xml"))out.add(n);}
        out.sort(Comparator.comparingInt(n->Integer.parseInt(n.replaceAll("[^0-9]",""))));return out;
    }

    private String build()throws Exception{
        if(word){
            X st=parse(z,"word/styles.xml");for(X s:st.all("style"))styles.put(s.attr("styleId"),s);docDefaults=st.find("docDefaults");
            X r=parse(z,"word/_rels/document.xml.rels");for(X x:r.all("Relationship"))rels.put(x.attr("Id"),x.attr("Target"));
        }else{
            X hd=parse(z,"Contents/header.xml");
            for(X n:hd.all("charPr"))charPr.put(n.attr("id"),n);for(X n:hd.all("paraPr"))paraPr.put(n.attr("id"),n);for(X n:hd.all("borderFill"))borderFill.put(n.attr("id"),n);
            for(X face:hd.all("fontface"))if(face.attr("lang").equalsIgnoreCase("HANGUL"))for(X font:face.all("font"))fonts.put(font.attr("id"),font.attr("face"));
            X man=parse(z,"Contents/content.hpf");for(X it:man.all("item"))bins.put(it.attr("id"),it.attr("href"));
        }
        List<String> names=parts(z,word);if(names.isEmpty())throw new IOException(L.t("문서 본문을 찾을 수 없습니다."));
        StringBuilder body=new StringBuilder();String page="";long sum=0;
        for(int i=0;i<names.size();i++){
            part=i;ZipEntry e=z.getEntry(names.get(i));if((sum+=Math.max(0,e.getSize()))>OfficeReader.LIMIT)throw new IOException(L.t("XML 크기 제한"));
            X root=parse(z,e);number(root);
            lastY=-1;multiColumn=false;if(!word)for(X c:root.all("colPr"))if(num(c.attr("colCount"),1)>1)multiColumn=true;
            if(page.isEmpty())page=word?wordPage(root):hwpxPage(root);
            if(i>0&&body.length()>0)body.append(OfficeReader.BREAK);
            body.append(node(root,false));
            if(body.length()>OfficeReader.LIMIT+IMAGE_BUDGET*4/3)throw new IOException(L.t("본문이 너무 큽니다."));
        }
        StringBuilder b=new StringBuilder("<div id='docpage' hidden data-kind='").append(word?"docx":"hwpx").append("' data-exact='").append(!word&&savedBreaks>0&&midBreaks==0?1:0).append("' data-editable='1' data-folio='").append(word||pageNumbers?1:0).append("'").append(page).append("></div>");
        if(!header.isEmpty())b.append("<template id='doc-header'>").append(header).append("</template>");
        if(!footer.isEmpty())b.append("<template id='doc-footer'>").append(footer).append("</template>");
        return b.append(body).toString();
    }

    static double num(String s,double fallback){try{return Double.parseDouble(s.trim());}catch(Exception e){return fallback;}}
    static String px(double v){return String.format(Locale.US,"%.1f",v);}
    private String hwpxPage(X root){
        X sec=root.find("secPr");if(!sec.exists())return "";X pp=sec.child("pagePr"),m=pp.child("margin");
        double w=num(pp.attr("width"),0),h=num(pp.attr("height"),0);if(w<=0||h<=0)return "";
        // OWPML: width/height는 늘 세로 기준(짧은 변=width)이고 방향은 landscape 속성으로만 정한다.
        // landscape="NARROWLY"면 가로 용지이고, 일부 도구는 이미 바꾸어 저장하므로 결과가 가로가 되도록 맞춘다.
        boolean landscape="NARROWLY".equalsIgnoreCase(pp.attr("landscape"));
        if(landscape==(w<h)){double t=w;w=h;h=t;}
        double l=num(m.attr("left"),0)+num(m.attr("gutter"),0),r=num(m.attr("right"),0),t=num(m.attr("top"),0),b=num(m.attr("bottom"),0),hh=num(m.attr("header"),0),fh=num(m.attr("footer"),0);
        return attrs(w/75,h/75,(t+hh)/75,(b+fh)/75,l/75,r/75,t/75,hh/75,b/75,fh/75);
    }
    private String wordPage(X root){
        X sec=X.NONE;for(X s:root.all("sectPr"))sec=s;if(!sec.exists())return "";X sz=sec.child("pgSz"),m=sec.child("pgMar");
        double w=num(sz.attr("w"),0),h=num(sz.attr("h"),0);if(w<=0||h<=0)return "";
        double t=num(m.attr("top"),1440),b=num(m.attr("bottom"),1440),l=num(m.attr("left"),1440)+num(m.attr("gutter"),0),r=num(m.attr("right"),1440),hd=num(m.attr("header"),720),ft=num(m.attr("footer"),720);
        for(X ref:sec.all("headerReference"))if(header.isEmpty()&&!ref.attr("type").equals("even")&&!ref.attr("type").equals("first"))header=subPart(ref.attr("id"));
        for(X ref:sec.all("footerReference"))if(footer.isEmpty()&&!ref.attr("type").equals("even")&&!ref.attr("type").equals("first"))footer=subPart(ref.attr("id"));
        return attrs(w/15,h/15,Math.abs(t)/15,Math.abs(b)/15,l/15,r/15,hd/15,Math.max(0,(Math.abs(t)-hd))/15,ft/15,Math.max(0,(Math.abs(b)-ft))/15);
    }
    private String subPart(String rid){
        String target=rels.get(rid);if(target==null)return "";
        try{X x=parse(z,"word/"+target);return node(x,true);}catch(Exception e){return "";}
    }
    private static String attrs(double w,double h,double t,double b,double l,double r,double ht,double hh,double fb,double fh){
        return " data-w='"+px(w)+"' data-h='"+px(h)+"' data-t='"+px(t)+"' data-b='"+px(b)+"' data-l='"+px(l)+"' data-r='"+px(r)+"' data-ht='"+px(ht)+"' data-hh='"+px(hh)+"' data-fb='"+px(fb)+"' data-fh='"+px(fh)+"'";
    }

    private String node(X n,boolean sub){
        String k=n.name;StringBuilder b=new StringBuilder();
        switch(k){
            case "#text":return n.parent!=null&&n.parent.name.equals("t")?OfficeReader.escape(n.text):"";
            case "p":return paragraph(n,sub);
            case "r":case "run":{
                if(!word){for(X c:n.kids)if(c.name.equals("ctrl"))collectCtrl(c);}
                b.append("<span style=\"").append(word?wordRun(n.child("rPr")):hwpxRun(n.attr("charPrIDRef"))).append("\">");
                for(X c:n.kids)b.append(node(c,sub));return b.append("</span>").toString();
            }
            case "tab":return n.parent!=null&&(n.parent.name.equals("tabs")||n.parent.name.equals("pPr"))?"":"\t";
            case "lineBreak":case "cr":return "<br>";
            case "br":return n.attr("type").equals("page")?(inTable(n)?"<br>":OfficeReader.BREAK):"<br>";
            case "lastRenderedPageBreak":return "";
            case "pageBreak":return inTable(n)?"<br>":OfficeReader.BREAK;
            case "tbl":return table(n,sub);
            case "pic":return word?"":hwpxPic(n);
            case "drawing":return word?wordDrawing(n):"";
            case "autoNum":if(n.attr("numType").equals("PAGE")){pageNumbers=true;return "<span class='pgno'>#</span>";}return "";
            case "fldSimple":if(n.attr("instr").trim().toUpperCase(Locale.ROOT).startsWith("PAGE")){return "<span class='pgno'>#</span>";}break;
            case "pPr":case "rPr":case "tcPr":case "tblPr":case "trPr":case "secPr":case "sectPr":case "cellSpan":case "cellAddr":case "cellSz":case "linesegarray":case "cellMargin":case "tblGrid":case "ctrl":case "instrText":case "del":case "footnoteReference":case "endnoteReference":case "sz":case "pos":case "outMargin":case "inMargin":case "caption":return "";
        }
        for(X c:n.kids)b.append(node(c,sub));
        return b.toString();
    }
    private static boolean inTable(X n){for(X p=n.parent;p!=null;p=p.parent)if(p.name.equals("tc"))return true;return false;}
    private void collectCtrl(X ctrl){
        for(X c:ctrl.kids){
            if(c.name.equals("pageNum"))pageNumbers=true;
            if(c.name.equals("header")&&header.isEmpty()&&!c.attr("applyPageType").equals("EVEN"))header=node(c.child("subList"),true);
            if(c.name.equals("footer")&&footer.isEmpty()&&!c.attr("applyPageType").equals("EVEN"))footer=node(c.child("subList"),true);
        }
    }

    private String paragraph(X n,boolean sub){
        StringBuilder b=new StringBuilder();String css;boolean br=false;
        int level=0;
        if(word){X pr=n.child("pPr");X st=styles.get(pr.child("pStyle").attr("val"));css=wordPara(pr,st);br=on(pr.child("pageBreakBefore"))||(st!=null&&on(st.child("pPr").child("pageBreakBefore")));
            String ol=pr.child("outlineLvl").exists()?pr.child("outlineLvl").attr("val"):st!=null?st.child("pPr").child("outlineLvl").attr("val"):"";
            if(!ol.isEmpty())level=(int)num(ol,9)+1;
            else if(st!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)^(heading|제목)\\s*(\\d)$").matcher(st.child("name").attr("val"));if(m.find())level=Integer.parseInt(m.group(2));}
            if(level>9)level=0;}
        else{css=hwpxPara(n.attr("paraPrIDRef"));br=n.attr("pageBreak").equals("1");X pp=paraPr.get(n.attr("paraPrIDRef"));if(pp!=null&&pp.child("heading").attr("type").equalsIgnoreCase("OUTLINE"))level=(int)num(pp.child("heading").attr("level"),0)+1;}
        boolean table=inTable(n);
        if(!word&&!sub&&!table&&n.parent!=null&&n.parent.name.equals("sec")){
            // 한글이 저장한 줄 배치: 세로 위치가 되돌아가면 그 줄부터 새 쪽
            boolean firstLine=true;
            for(X seg:n.child("linesegarray").kids){if(!seg.name.equals("lineseg"))continue;int y=(int)num(seg.attr("vertpos"),-1);if(y<0)continue;
                boolean reset=!multiColumn&&lastY>=0&&y<lastY-50;
                if(reset){if(firstLine&&num(seg.attr("textpos"),0)==0){if(!br){br=true;savedBreaks++;}}else midBreaks++;}
                lastY=y;firstLine=false;}
        }
        if(!sub&&!table&&br)b.append(OfficeReader.BREAK);
        boolean edit=!sub&&n.pi>=0&&!n.has(LOCKED);
        b.append("<div class='p hp'").append(edit?" data-k='x"+part+"."+n.pi+"'":"").append(level>0&&!sub&&!table?" data-h='"+Math.min(7,level)+"' data-hid='h"+(headings++)+"'":"").append(" style=\"").append(css).append("\">");
        for(X c:n.kids)b.append(node(c,sub));
        b.append("</div>");
        if(word&&!sub&&!table){X sp=n.child("pPr").child("sectPr");if(sp.exists()&&!sp.child("type").attr("val").equals("continuous"))b.append(OfficeReader.BREAK);}
        return b.toString();
    }
    /** 셀 안쪽 여백(HWPUNIT). 범위를 벗어난 값(기본값 표시)은 0 */
    private static String margin(String v){double d=num(v,0);return px(d<0||d>20000?0:d/75);}
    static boolean on(X n){return n.exists()&&!Arrays.asList("0","false","off").contains(n.attr("val"));}

    // ── 한글(HWPX) 모양 ──
    private String hwpxRun(String id){
        X st=charPr.get(id);if(st==null)return "";StringBuilder s=new StringBuilder();
        double h=num(st.attr("height"),0)/100;if(h>=1&&h<=400)s.append(String.format(Locale.US,"font-size:calc(%.2fpt * var(--scale));",h));
        String face=fonts.get(st.child("fontRef").attr("hangul"));if(face!=null)s.append(HwpView.family(face));
        if(st.child("bold").exists())s.append("font-weight:bold;");if(st.child("italic").exists())s.append("font-style:italic;");
        boolean u=st.child("underline").exists()&&!st.child("underline").attr("type").equalsIgnoreCase("NONE"),k=st.child("strikeout").exists()&&!st.child("strikeout").attr("shape").equalsIgnoreCase("NONE");
        if(u||k)s.append("text-decoration:").append(u?"underline ":"").append(k?"line-through":"").append(';');
        if(st.child("supscript").exists())s.append("vertical-align:super;font-size:smaller;");if(st.child("subscript").exists())s.append("vertical-align:sub;font-size:smaller;");
        s.append(OfficeReader.color(st.attr("textColor")).replace("color:#000000;",""));
        String shade=st.attr("shadeColor");if(shade.matches("#[0-9a-fA-F]{6}")&&!shade.equalsIgnoreCase("#FFFFFF"))s.append("background:").append(shade).append(';');
        double sp=num(st.child("spacing").attr("hangul"),0),ratio=num(st.child("ratio").attr("hangul"),100);
        if(sp!=0||ratio<100)s.append(String.format(Locale.US,"letter-spacing:%.3fem;",(sp-(ratio<100?(100-ratio)*0.25:0))/100));
        return s.toString();
    }
    private String hwpxPara(String id){
        X pp=paraPr.get(id);if(pp==null)return "";StringBuilder s=new StringBuilder();
        String al=pp.child("align").attr("horizontal").toUpperCase(Locale.ROOT);
        s.append(al.equals("LEFT")?"text-align:left;":al.equals("RIGHT")?"text-align:right;":al.equals("CENTER")?"text-align:center;":al.startsWith("DISTRIBUTE")?"text-align:justify;text-align-last:justify;":"text-align:justify;");
        X src=pp;boolean half=false;X sw=pp.child("switch");
        if(sw.exists()){X cs=sw.child("case");if(cs.exists()&&cs.child("margin").exists())src=cs;else{src=sw.child("default");half=true;}}
        X m=src.child("margin"),ls=src.child("lineSpacing");
        if(m.exists()){
            String left=len(m.child("left"),half),right=len(m.child("right"),half),top=len(m.child("prev"),half),bottom=len(m.child("next"),half);
            X in=m.child("intent");double iv=num(in.attr("value"),0);String ind=len(in,half);
            if(iv<0)s.append("padding-left:calc(").append(left).append(" + ").append(ind.replace("-","")).append(");text-indent:").append(ind).append(';');
            else{s.append("padding-left:").append(left).append(';');if(iv>0)s.append("text-indent:").append(ind).append(';');}
            s.append("padding-right:").append(right).append(";margin:").append(top).append(" 0 ").append(bottom).append(" 0;");
        }else s.append("margin:0;");
        if(ls.exists()){double v=num(ls.attr("value"),0);String t=ls.attr("type").toUpperCase(Locale.ROOT);
            if(t.equals("PERCENT")){if(v>=50&&v<=500)s.append(String.format(Locale.US,"line-height:%.2f;",v/100));}
            else if(v>0){double pv=(half?v/2:v)/75;s.append(t.equals("BETWEEN_LINES")?"line-height:calc(1.15em + "+px(pv)+"px);":"line-height:"+px(pv)+"px;");}}
        return s.toString();
    }
    private static String len(X v,boolean half){
        if(!v.exists())return "0px";double n=num(v.attr("value"),0);String unit=v.attr("unit").toUpperCase(Locale.ROOT);
        if(unit.equals("CHAR"))return String.format(Locale.US,"%.2fem",n);return px((half?n/2:n)/75)+"px";
    }
    private String hwpxPic(X n){
        X img=n.find("img");String href=bins.get(img.attr("binaryItemIDRef"));
        X sz=n.child("sz");if(!sz.exists())sz=n.child("curSz");double w=num(sz.attr("width"),0)/75,h=num(sz.attr("height"),0)/75;
        boolean inline=n.child("pos").attr("treatAsChar").equals("1");
        return image(href==null?null:href,w,h,inline);
    }

    // ── 워드(DOCX) 모양 ──
    private String wordPara(X pr,X st){
        StringBuilder s=new StringBuilder();X def=docDefaults.child("pPrDefault").child("pPr");
        X based=st==null?null:styles.get(st.child("basedOn").attr("val"));
        String jc=first(pr.child("jc"),st==null?X.NONE:st.child("pPr").child("jc"),based==null?X.NONE:based.child("pPr").child("jc")).attr("val");
        s.append(jc.equals("center")?"text-align:center;":jc.equals("right")||jc.equals("end")?"text-align:right;":jc.equals("both")||jc.equals("distribute")?"text-align:justify;":"text-align:left;");
        X sp=merge("spacing",def,based,st,pr),ind=merge("ind",def,based,st,pr);
        double before=num(sp.attr("before"),0)/15,after=num(sp.attr("after"),0)/15;
        s.append("margin:").append(px(before)).append("px 0 ").append(px(after)).append("px 0;");
        String rule=sp.attr("lineRule");double line=num(sp.attr("line"),0);
        if(line>0){if(rule.isEmpty()||rule.equals("auto"))s.append(String.format(Locale.US,"line-height:%.2f;",line/240*1.15));else s.append("line-height:").append(px(line/15)).append("px;");}
        double left=num(ind.attr("left").isEmpty()?ind.attr("start"):ind.attr("left"),0)/15,right=num(ind.attr("right").isEmpty()?ind.attr("end"):ind.attr("right"),0)/15,first=num(ind.attr("firstLine"),0)/15,hang=num(ind.attr("hanging"),0)/15;
        if(hang>0)s.append("padding-left:").append(px(left)).append("px;text-indent:-").append(px(hang)).append("px;");
        else{s.append("padding-left:").append(px(left)).append("px;");if(first>0)s.append("text-indent:").append(px(first)).append("px;");}
        if(right>0)s.append("padding-right:").append(px(right)).append("px;");
        s.append(wordRun(docDefaults.child("rPrDefault").child("rPr")));if(based!=null)s.append(wordRun(based.child("rPr")));if(st!=null)s.append(wordRun(st.child("rPr")));
        return s.toString();
    }
    private static X first(X... xs){for(X x:xs)if(x.exists())return x;return X.NONE;}
    /** 여러 단계(기본값 < 바탕 스타일 < 스타일 < 문단)의 같은 요소 속성을 합친다 */
    private static X merge(String name,X def,X based,X st,X pr){
        X out=new X(name,null);for(X src:new X[]{def,based==null?X.NONE:based.child("pPr"),st==null?X.NONE:st.child("pPr"),pr}){X c=src.child(name);if(c.exists())out.a.putAll(c.a);}return out;
    }
    private String wordRun(X pr){
        if(!pr.exists())return "";StringBuilder s=new StringBuilder();
        X rs=styles.get(pr.child("rStyle").attr("val"));if(rs!=null)s.append(wordRun(rs.child("rPr")));
        double sz=num(pr.child("sz").attr("val"),0)/2;if(sz>=1&&sz<=400)s.append(String.format(Locale.US,"font-size:calc(%.2fpt * var(--scale));",sz));
        X f=pr.child("rFonts");String face=!f.attr("eastAsia").isEmpty()?f.attr("eastAsia"):!f.attr("ascii").isEmpty()?f.attr("ascii"):f.attr("hAnsi");if(!face.isEmpty())s.append(HwpView.family(face));
        if(pr.child("b").exists())s.append(on(pr.child("b"))?"font-weight:bold;":"font-weight:normal;");
        if(pr.child("i").exists())s.append(on(pr.child("i"))?"font-style:italic;":"font-style:normal;");
        boolean u=pr.child("u").exists()&&!pr.child("u").attr("val").equals("none"),k=on(pr.child("strike"))||on(pr.child("dstrike"));
        if(u||k)s.append("text-decoration:").append(u?"underline ":"").append(k?"line-through":"").append(';');
        String c=pr.child("color").attr("val");if(!c.equalsIgnoreCase("auto"))s.append(OfficeReader.color(c));
        String hl=pr.child("highlight").attr("val");if(!hl.isEmpty()&&!hl.equals("none"))s.append("background:").append(hl.replaceAll("(?i)^dark","dark")).append(';');
        String fill=pr.child("shd").attr("fill");if(fill.matches("[0-9a-fA-F]{6}")&&!fill.equalsIgnoreCase("FFFFFF"))s.append("background:#").append(fill).append(';');
        String va=pr.child("vertAlign").attr("val");if(va.equals("superscript"))s.append("vertical-align:super;font-size:smaller;");else if(va.equals("subscript"))s.append("vertical-align:sub;font-size:smaller;");
        double spc=num(pr.child("spacing").attr("val"),0);if(spc!=0)s.append("letter-spacing:").append(px(spc/15)).append("px;");
        return s.toString();
    }
    private String wordDrawing(X n){
        X ext=n.find("extent");double w=num(ext.attr("cx"),0)/9525,h=num(ext.attr("cy"),0)/9525;
        String rid=n.find("blip").attr("embed");String target=rels.get(rid);
        return image(target==null?null:"word/"+target.replace("../",""),w,h,n.find("inline").exists());
    }

    // ── 표 ──
    private String table(X n,boolean sub){
        StringBuilder b=new StringBuilder();double width=0;
        if(word){X w=n.child("tblPr").child("tblW");if(w.attr("type").equals("dxa"))width=num(w.attr("w"),0)/15;}
        else width=num(n.child("sz").attr("width"),0)/75;
        b.append("<table").append(width>0?" class='ht' style='border-collapse:collapse;table-layout:fixed;width:"+px(width)+"px'":"").append(">");
        for(X tr:n.kids){
            if(!tr.name.equals("tr"))continue;b.append("<tr>");
            for(X tc:tr.kids){
                if(!tc.name.equals("tc"))continue;StringBuilder st=new StringBuilder();int cs,rs;
                if(word){X pr=tc.child("tcPr");cs=(int)Math.max(1,Math.min(100,num(pr.child("gridSpan").attr("val"),1)));rs=1;
                    if(pr.child("vMerge").exists()&&!pr.child("vMerge").attr("val").equals("restart"))continue;
                    if(pr.child("vMerge").attr("val").equals("restart")){int r=1;X next=tr;List<X> rows=n.kids;int ri=rows.indexOf(tr),ci=colIndex(tr,tc);for(int i=ri+1;i<rows.size();i++){X cell=cellAt(rows.get(i),ci);if(cell!=null&&cell.child("tcPr").child("vMerge").exists()&&!cell.child("tcPr").child("vMerge").attr("val").equals("restart"))r++;else break;}rs=r;}
                    double cw=num(pr.child("tcW").attr("w"),0);if(pr.child("tcW").attr("type").equals("dxa")&&cw>0)st.append(String.format(Locale.US,"width:%.2fpt;",cw/20));
                    String fill=pr.child("shd").attr("fill");if(fill.matches("[0-9a-fA-F]{6}")&&!fill.equalsIgnoreCase("FFFFFF"))st.append("background:#").append(fill).append(';');}
                else{X span=tc.child("cellSpan");cs=(int)Math.max(1,Math.min(100,num(span.attr("colSpan"),1)));rs=(int)Math.max(1,Math.min(100,num(span.attr("rowSpan"),1)));
                    X sz=tc.child("cellSz");double cw=num(sz.attr("width"),0),ch=num(sz.attr("height"),0);if(cw>0)st.append(String.format(Locale.US,"width:%.2fpt;",cw/100));if(ch>0)st.append("height:").append(px(ch/75)).append("px;");
                    X m=tc.attr("hasMargin").equals("1")?tc.child("cellMargin"):n.child("inMargin");if(m.exists())st.append("padding:").append(margin(m.attr("top"))).append("px ").append(margin(m.attr("right"))).append("px ").append(margin(m.attr("bottom"))).append("px ").append(margin(m.attr("left"))).append("px;");
                    st.append(hwpxBorder(tc.attr("borderFillIDRef")));
                    String va=tc.child("subList").attr("vertAlign").toUpperCase(Locale.ROOT);if(va.equals("CENTER"))st.append("vertical-align:middle;");else if(va.equals("BOTTOM"))st.append("vertical-align:bottom;");}
                b.append("<td colspan='").append(cs).append("' rowspan='").append(rs).append("' style=\"").append(st).append("\">");
                for(X c:tc.kids)b.append(node(c,sub));
                b.append("</td>");
            }
            b.append("</tr>");
        }
        return b.append("</table>").toString();
    }
    private static int colIndex(X tr,X tc){int i=0;for(X c:tr.kids){if(!c.name.equals("tc"))continue;if(c==tc)return i;i+=(int)Math.max(1,num(c.child("tcPr").child("gridSpan").attr("val"),1));}return i;}
    private static X cellAt(X tr,int col){int i=0;for(X c:tr.kids){if(!c.name.equals("tc"))continue;if(i==col)return c;i+=(int)Math.max(1,num(c.child("tcPr").child("gridSpan").attr("val"),1));if(i>col)return null;}return null;}
    private String hwpxBorder(String id){
        X bf=borderFill.get(id);if(bf==null)return "";StringBuilder s=new StringBuilder();
        for(String side:new String[]{"left","right","top","bottom"}){X e=bf.child(side+"Border");s.append("border-").append(side).append(':').append(edge(e)).append(';');}
        X brush=bf.find("winBrush");String face=brush.attr("faceColor");if(face.matches("#[0-9a-fA-F]{6}")&&!face.equalsIgnoreCase("#FFFFFF"))s.append("background:").append(face).append(';');
        return s.toString();
    }
    private static String edge(X e){
        String t=e.attr("type").toUpperCase(Locale.ROOT);if(!e.exists()||t.isEmpty()||t.equals("NONE"))return "none";
        double mm=num(e.attr("width").replaceAll("[^0-9.]",""),0.12),w=Math.max(1,Math.round(mm*3.78*10)/10.0);
        String style=t.contains("DASH")?"dashed":t.contains("DOT")?"dotted":t.contains("DOUBLE")||t.contains("THICK")?"double":"solid";if(style.equals("double"))w=Math.max(3,w);
        String c=e.attr("color");return String.format(Locale.US,"%.1fpx %s %s",w,style,c.matches("#[0-9a-fA-F]{6}")?c:"#000");
    }

    // ── 그림 ──
    private String image(String path,double w,double h,boolean inline){
        String size=(w>0?"width:"+px(w)+"px;":"")+(h>0?"height:"+px(h)+"px;":"");String img=null;
        if(path!=null){
            ZipEntry e=z.getEntry(path);if(e==null&&!path.startsWith("Contents/"))e=z.getEntry("Contents/"+path);
            if(e!=null&&e.getSize()>=0&&imageBytes+e.getSize()<=IMAGE_BUDGET){
                try(InputStream in=z.getInputStream(e)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];for(int n;(n=in.read(buf))!=-1;){out.write(buf,0,n);if(out.size()>IMAGE_BUDGET)break;}
                    byte[] d=out.toByteArray();String ext=path.contains(".")?path.substring(path.lastIndexOf('.')+1).toLowerCase(Locale.ROOT):"";String mime=HwpView.mime(ext,d);
                    if(mime!=null&&imageBytes+d.length<=IMAGE_BUDGET){imageBytes+=d.length;img="<img alt='' src='data:"+mime+";base64,"+Base64.getEncoder().encodeToString(d)+"' style='display:block;"+size+"'>";}}
                catch(Exception ignored){}
            }
        }
        if(img==null)img="<span class='noimg' style='display:block;"+(size.isEmpty()?"width:120px;height:80px;":size)+"'>"+L.t("그림")+"</span>";
        return inline?"<span style='display:inline-block;vertical-align:bottom;text-indent:0'>"+img+"</span>":"<div class='gso' style='display:table;margin:4px auto;text-indent:0'>"+img+"</div>";
    }

    // ───────────── 저장 ─────────────
    static int edit(File src,boolean word,Map<String,String> edits,OutputStream out)throws Exception{
        Map<Integer,Map<Integer,String>> byPart=new TreeMap<>();
        for(Map.Entry<String,String> e:edits.entrySet()){
            String[] k=e.getKey().split("\\.");if(k.length!=2||!k[0].startsWith("x"))throw new IOException(L.t("잘못된 문단 위치: ")+e.getKey());
            byPart.computeIfAbsent(Integer.parseInt(k[0].substring(1)),x->new TreeMap<>()).put(Integer.parseInt(k[1]),e.getValue());
        }
        Map<String,byte[]> replaced=new HashMap<>();int n=0;
        try(ZipFile z=new ZipFile(src)){
            List<String> names=parts(z,word);
            for(Map.Entry<Integer,Map<Integer,String>> pe:byPart.entrySet()){
                if(pe.getKey()<0||pe.getKey()>=names.size())throw new IOException(L.t("본문 파트를 찾지 못했어요."));
                String name=names.get(pe.getKey());Document doc;
                try(InputStream in=new OfficeReader.Bounded(z.getInputStream(z.getEntry(name)))){doc=builder().parse(in);}
                NodeList ps=doc.getElementsByTagNameNS("*","p");
                for(Map.Entry<Integer,String> te:pe.getValue().entrySet()){
                    int i=te.getKey();if(i<0||i>=ps.getLength())throw new IOException(L.t("바꿀 문단을 찾지 못했어요."));
                    Element p=(Element)ps.item(i);if(locked(p))throw new IOException(L.t("표·그림이 들어 있는 문단은 바꿀 수 없어요."));
                    if(word)setWord(p,HwpEdit.normalize(te.getValue()));else setHwpx(p,HwpEdit.normalize(te.getValue()));n++;
                }
                doc.setXmlStandalone(true);
                Transformer t=TransformerFactory.newInstance().newTransformer();t.setOutputProperty(OutputKeys.ENCODING,"UTF-8");t.setOutputProperty(OutputKeys.INDENT,"no");
                ByteArrayOutputStream buf=new ByteArrayOutputStream();t.transform(new DOMSource(doc),new StreamResult(buf));replaced.put(name,buf.toByteArray());
            }
            rezip(z,replaced,out);
        }
        return n;
    }
    static DocumentBuilder builder()throws Exception{
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setNamespaceAware(true);f.setExpandEntityReferences(false);
        try{f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);}catch(Exception ignored){}
        DocumentBuilder b=f.newDocumentBuilder();b.setEntityResolver((p,s)->new org.xml.sax.InputSource(new StringReader("")));return b;
    }
    static boolean locked(Element p){
        NodeList all=p.getElementsByTagNameNS("*","*");
        for(int i=0;i<all.getLength();i++){String ln=all.item(i).getLocalName();if(ln!=null&&LOCKED.contains(ln))return true;}
        return false;
    }
    private static List<Element> kids(Element e,String local){List<Element> out=new ArrayList<>();for(Node c=e.getFirstChild();c!=null;c=c.getNextSibling())if(c instanceof Element&&local.equals(c.getLocalName()))out.add((Element)c);return out;}
    private static Element make(Document d,Element like,String local){String prefix=like.getPrefix();return d.createElementNS(like.getNamespaceURI(),prefix==null?local:prefix+":"+local);}

    private static void setHwpx(Element p,String text){
        Document d=p.getOwnerDocument();List<Element> runs=kids(p,"run");
        if(runs.isEmpty()){Element r=make(d,p,"run");Element first=kids(p,"linesegarray").isEmpty()?null:kids(p,"linesegarray").get(0);p.insertBefore(r,first);runs.add(r);}
        Element target=null;for(Element r:runs)if(!kids(r,"t").isEmpty()){target=r;break;}
        if(target==null)target=runs.get(0);
        Element tabProto=null;
        for(Element r:runs)for(Element t:kids(r,"t")){if(tabProto==null&&!kids(t,"tab").isEmpty())tabProto=kids(t,"tab").get(0);if(r!=target||t!=kids(target,"t").get(0))r.removeChild(t);}
        Element t=kids(target,"t").isEmpty()?null:kids(target,"t").get(0);
        if(t==null){t=make(d,target,"t");target.appendChild(t);}
        while(t.getFirstChild()!=null)t.removeChild(t.getFirstChild());
        StringBuilder chunk=new StringBuilder();
        for(char c:text.toCharArray()){
            if(c=='\t'||c=='\n'){if(chunk.length()>0){t.appendChild(d.createTextNode(chunk.toString()));chunk.setLength(0);}t.appendChild(c=='\t'?(tabProto!=null?tabProto.cloneNode(true):make(d,t,"tab")):make(d,t,"lineBreak"));}
            else chunk.append(c);
        }
        if(chunk.length()>0)t.appendChild(d.createTextNode(chunk.toString()));
        if(text.isEmpty())target.removeChild(t);
        for(Element seg:kids(p,"linesegarray"))p.removeChild(seg);
    }
    private static void setWord(Element p,String text){
        Document d=p.getOwnerDocument();List<Element> runs=kids(p,"r");
        if(runs.isEmpty()){Element r=make(d,p,"r");p.appendChild(r);runs.add(r);}
        Element target=null;for(Element r:runs)if(!kids(r,"t").isEmpty()){target=r;break;}
        if(target==null)target=runs.get(0);
        for(Element r:runs){for(String ln:new String[]{"t","tab","cr"})for(Element x:kids(r,ln))r.removeChild(x);for(Element x:kids(r,"br"))if(!"page".equals(attrLocal(x,"type")))r.removeChild(x);}
        StringBuilder chunk=new StringBuilder();
        for(char c:(text+"\u0000").toCharArray()){
            if(c=='\t'||c=='\n'||c==0){
                if(chunk.length()>0){Element t=make(d,target,"t");t.setAttributeNS("http://www.w3.org/XML/1998/namespace","xml:space","preserve");t.appendChild(d.createTextNode(chunk.toString()));target.appendChild(t);chunk.setLength(0);}
                if(c=='\t')target.appendChild(make(d,target,"tab"));else if(c=='\n')target.appendChild(make(d,target,"br"));
            }else chunk.append(c);
        }
    }
    private static String attrLocal(Element e,String local){for(int i=0;i<e.getAttributes().getLength();i++){Node a=e.getAttributes().item(i);if(local.equals(a.getLocalName()))return a.getNodeValue();}return "";}

    /** 원래 순서·압축 방식을 지키며 zip을 다시 쓴다(mimetype은 압축 없이 맨 앞) */
    static void rezip(ZipFile z,Map<String,byte[]> replaced,OutputStream out)throws IOException{
        ZipOutputStream zo=new ZipOutputStream(out);
        Enumeration<? extends ZipEntry> es=z.entries();
        while(es.hasMoreElements()){
            ZipEntry e=es.nextElement();byte[] data=replaced.get(e.getName());
            if(data==null){ByteArrayOutputStream b=new ByteArrayOutputStream();try(InputStream in=z.getInputStream(e)){byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;)b.write(buf,0,n);}data=b.toByteArray();}
            ZipEntry ne=new ZipEntry(e.getName());
            if(e.getMethod()==ZipEntry.STORED){CRC32 crc=new CRC32();crc.update(data);ne.setMethod(ZipEntry.STORED);ne.setSize(data.length);ne.setCompressedSize(data.length);ne.setCrc(crc.getValue());}
            else ne.setMethod(ZipEntry.DEFLATED);
            if(e.getTime()>0)ne.setTime(e.getTime());
            zo.putNextEntry(ne);zo.write(data);zo.closeEntry();
        }
        zo.finish();zo.flush();
    }
}
