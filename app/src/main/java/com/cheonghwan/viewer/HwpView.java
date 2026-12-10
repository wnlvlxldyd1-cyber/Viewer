package com.cheonghwan.viewer;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bindata.EmbeddedBinaryData;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.*;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.CtrlHeaderGso;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.autonumber.NumberSort;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.gso.GsoHeaderProperty;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.gso.RelativeArrange;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.gso.TextFlowMethod;
import kr.dogfoot.hwplib.object.bodytext.control.gso.*;
import kr.dogfoot.hwplib.object.bodytext.control.gso.textbox.TextVerticalAlignment;
import kr.dogfoot.hwplib.object.bodytext.control.sectiondefine.PageDef;
import kr.dogfoot.hwplib.object.bodytext.control.sectiondefine.PaperDirection;
import kr.dogfoot.hwplib.object.bodytext.control.table.Cell;
import kr.dogfoot.hwplib.object.bodytext.control.table.ListHeaderForCell;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.bodytext.paragraph.ParagraphList;
import kr.dogfoot.hwplib.object.bodytext.paragraph.charshape.CharPositionShapeIdPair;
import kr.dogfoot.hwplib.object.bodytext.paragraph.lineseg.LineSegItem;
import kr.dogfoot.hwplib.object.bodytext.paragraph.text.HWPChar;
import kr.dogfoot.hwplib.object.bodytext.paragraph.text.HWPCharType;
import kr.dogfoot.hwplib.object.docinfo.BinData;
import kr.dogfoot.hwplib.object.docinfo.BorderFill;
import kr.dogfoot.hwplib.object.docinfo.CharShape;
import kr.dogfoot.hwplib.object.docinfo.DocInfo;
import kr.dogfoot.hwplib.object.docinfo.FaceName;
import kr.dogfoot.hwplib.object.docinfo.ParaShape;
import kr.dogfoot.hwplib.object.docinfo.Bullet;
import kr.dogfoot.hwplib.object.docinfo.Numbering;
import kr.dogfoot.hwplib.object.docinfo.numbering.LevelNumbering;
import kr.dogfoot.hwplib.object.docinfo.numbering.ParagraphHeadInfo;
import kr.dogfoot.hwplib.object.docinfo.numbering.ParagraphNumberFormat;
import kr.dogfoot.hwplib.object.docinfo.parashape.ParaHeadShape;
import kr.dogfoot.hwplib.object.bodytext.control.ctrlheader.gso.HorzRelTo;
import kr.dogfoot.hwplib.object.docinfo.borderfill.BorderType;
import kr.dogfoot.hwplib.object.docinfo.borderfill.EachBorder;
import kr.dogfoot.hwplib.object.docinfo.borderfill.fillinfo.FillInfo;
import kr.dogfoot.hwplib.object.docinfo.charshape.UnderLineSort;
import kr.dogfoot.hwplib.object.docinfo.parashape.Alignment;
import kr.dogfoot.hwplib.object.docinfo.parashape.LineSpaceSort;
import kr.dogfoot.hwplib.object.etc.Color4Byte;
import kr.dogfoot.hwplib.reader.HWPReader;
import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 한글(HWP) 문서를 원본 쪽 모양에 가깝게 HTML로 그린다.
 * 용지 크기·여백, 문단 여백·들여쓰기·줄 간격, 글꼴·자간·색, 표 테두리·배경, 그림, 글상자, 머리말·꼬리말, 쪽 번호를 옮긴다.
 * 편집할 수 있는 문단에는 data-k(문단 위치 키)를 붙인다. 키 형식은 HwpEdit과 같다.
 */
final class HwpView {
    static final long IMAGE_BUDGET=16L*1024*1024;
    private final HWPFile h;private final DocInfo info;private final boolean editable;
    private final Map<Integer,String> charCss=new HashMap<>(),paraCss=new HashMap<>();
    private long imageBytes=0,contentWidth=0,leftEdge=0;private boolean pageNumbers=false;private int depth=0,outlineId=1;
    private final Map<Integer,int[]> counters=new HashMap<>();private int headings=0,paragraphs=0,linedParagraphs=0,lastY=-1;private boolean multiColumn=false,margins=false;
    private static final String AUTO_BREAK="<!--viewer-auto-pagebreak-->",LINE_BREAK="<span class='pagebreak lb'></span>";
    private int bodyLines=0,autoParaBreaks=0,autoLineBreaks=0;
    private final ArrayDeque<Boolean> recentBreaks=new ArrayDeque<>();private int recentCount=0;private boolean denseBreaks=false,pendingAutoBreak=false;

    private HwpView(HWPFile h){this.h=h;info=h.getDocInfo();editable=!h.getFileHeader().isDistribution();}

    static String render(File f)throws Exception{
        HWPFile h=HWPReader.fromFile(f.getAbsolutePath());
        if(h==null)throw new IOException(L.t("한글 문서를 읽을 수 없습니다."));
        return new HwpView(h).build();
    }

    private String build()throws IOException{
        StringBuilder body=new StringBuilder();String header="",footer="";PageDef page=null;
        List<Section> sections=h.getBodyText().getSectionList();
        for(int si=0;si<sections.size();si++){
            Section s=sections.get(si);if(si>0&&body.length()>0&&!body.toString().endsWith(OfficeReader.BREAK))body.append(OfficeReader.BREAK);
            lastY=-1;multiColumn=false;
            for(int pi=0;pi<s.getParagraphCount()&&!multiColumn;pi++){Paragraph p=s.getParagraph(pi);if(p.getControlList()!=null)for(Control c:p.getControlList())if(c instanceof ControlColumnDefine&&((ControlColumnDefine)c).getHeader().getProperty().getColumnCount()>1)multiColumn=true;}
            for(int pi=0;pi<s.getParagraphCount();pi++){
                Paragraph p=s.getParagraph(pi);
                if(p.getControlList()!=null)for(Control c:p.getControlList()){
                    if(c instanceof ControlSectionDefine){ControlSectionDefine sd=(ControlSectionDefine)c;if(sd.getHeader()!=null&&sd.getHeader().getNumberParaShapeId()>0)outlineId=sd.getHeader().getNumberParaShapeId();
                        if(page==null){page=sd.getPageDef();long w=page.getProperty().getPaperDirection()==PaperDirection.Landscape?page.getPaperHeight():page.getPaperWidth();leftEdge=page.getLeftMargin()+page.getGutterMargin();contentWidth=Math.max(0,w-leftEdge-page.getRightMargin());}}
                    if(header.isEmpty()&&c instanceof ControlHeader){margins=true;try{header=list(((ControlHeader)c).getParagraphList(),null);}finally{margins=false;}}
                    if(footer.isEmpty()&&c instanceof ControlFooter){margins=true;try{footer=list(((ControlFooter)c).getParagraphList(),null);}finally{margins=false;}}
                    if(c instanceof ControlPageNumberPosition)pageNumbers=true;
                }
                body.append(paragraph(p,editable?"s"+si+".p"+pi:null,pi==0&&si==0));
                if(body.length()>OfficeReader.LIMIT+IMAGE_BUDGET*4/3)throw new IOException(L.t("본문이 너무 큽니다."));
            }
        }
        StringBuilder b=new StringBuilder();
        b.append("<div id='docpage' hidden data-kind='hwp' data-exact='").append(paragraphs>0&&linedParagraphs*10>=paragraphs*8?1:0).append("' data-editable='").append(editable?1:0).append("' data-folio='").append(pageNumbers?1:0).append('\'');
        if(page!=null){
            double w=page.getPaperWidth(),ht=page.getPaperHeight();if(page.getProperty().getPaperDirection()==PaperDirection.Landscape){double t=w;w=ht;ht=t;}
            b.append(" data-w='").append(px(w)).append("' data-h='").append(px(ht)).append("' data-t='").append(px(page.getTopMargin()+page.getHeaderMargin()))
             .append("' data-b='").append(px(page.getBottomMargin()+page.getFooterMargin())).append("' data-l='").append(px(page.getLeftMargin()+page.getGutterMargin()))
             .append("' data-r='").append(px(page.getRightMargin())).append("' data-ht='").append(px(page.getTopMargin())).append("' data-hh='").append(px(page.getHeaderMargin()))
             .append("' data-fb='").append(px(page.getBottomMargin())).append("' data-fh='").append(px(page.getFooterMargin())).append('\'');
        }
        b.append("></div>");
        if(!header.isEmpty())b.append("<template id='doc-header'>").append(header).append("</template>");
        if(!footer.isEmpty())b.append("<template id='doc-footer'>").append(footer).append("</template>");
        return b.append(tidyBreaks(body.toString())).toString();
    }

    // 뒷부분에 집중된 오류도 검출한다(최근 12줄 중 5개 이상).
    private void recordBodyLine(){bodyLines++;recentBreaks.addLast(pendingAutoBreak);if(pendingAutoBreak)recentCount++;pendingAutoBreak=false;if(recentBreaks.size()>12&&recentBreaks.removeFirst())recentCount--;if(recentBreaks.size()==12&&recentCount>=5)denseBreaks=true;}
    // 명시적 쪽 나눔은 보존하고, 줄 배치에서 유추한 표시만 과다하면 버린다.
    private String tidyBreaks(String body){
        boolean excessive=autoLineBreaks>=4&&(long)autoLineBreaks*3>bodyLines;
        boolean excessiveAll=denseBreaks||((long)autoParaBreaks+autoLineBreaks>=4&&((long)autoParaBreaks+autoLineBreaks)*3>bodyLines);
        if(excessive||excessiveAll)body=body.replace(LINE_BREAK,"");
        body=body.replace(AUTO_BREAK,excessiveAll?"":OfficeReader.BREAK);
        return PageBreaks.tidy(body);
    }

    private static String px(double hwpunit){return String.format(Locale.US,"%.1f",hwpunit/75.0);}
    /** 문단 모양의 여백 값: 짝수 = HWPUNIT×2, 홀수 = 글자 단위 */
    private static String len(int raw){if((raw&1)!=0)return String.format(Locale.US,"%.2fem",(raw-1)/2.0);return px(raw/2.0)+"px";}
    private static String color(Color4Byte c){return String.format("#%02x%02x%02x",c.getR()&255,c.getG()&255,c.getB()&255);}
    private static boolean blank(Color4Byte c){return c==null||c.getValue()==0xffffffffL||((c.getR()&255)==255&&(c.getG()&255)==255&&(c.getB()&255)==255);}

    static String family(String name){
        String n=name==null?"":name;String safe=n.replaceAll("[^0-9A-Za-z가-힣 _-]","");
        boolean serif=n.matches("(?i).*(바탕|명조|궁서|신명|Batang|Myeong|Gungsuh|Serif|Times|Georgia|Garamond).*");
        return "font-family:"+(safe.isEmpty()?"":"'"+safe+"',")+(serif?"'HwpSerif','Noto Serif CJK KR','Noto Serif KR',serif;":"'Noto Sans CJK KR','Noto Sans KR',sans-serif;");
    }

    private String charStyle(int id){
        return charCss.computeIfAbsent(id,k->{
            if(k<0||k>=info.getCharShapeList().size())return "";
            CharShape cs=info.getCharShapeList().get(k);StringBuilder s=new StringBuilder();
            double pt=cs.getBaseSize()/100.0;if(pt>=1&&pt<=400)s.append(String.format(Locale.US,"font-size:calc(%.2fpt * var(--scale));",pt));
            int face=cs.getFaceNameIds().getHangul();List<FaceName> faces=info.getHangulFaceNameList();
            if(face>=0&&face<faces.size())s.append(family(faces.get(face).getName()));
            if(cs.getProperty().isBold())s.append("font-weight:bold;");
            if(cs.getProperty().isItalic())s.append("font-style:italic;");
            boolean under=cs.getProperty().getUnderLineSort()!=UnderLineSort.None,strike=cs.getProperty().isStrikeLine();
            if(under||strike)s.append("text-decoration:").append(under?"underline ":"").append(strike?"line-through":"").append(';');
            if(cs.getProperty().isSuperScript())s.append("vertical-align:super;font-size:calc(").append(String.format(Locale.US,"%.2f",pt*.7)).append("pt * var(--scale));");
            else if(cs.getProperty().isSubScript())s.append("vertical-align:sub;font-size:calc(").append(String.format(Locale.US,"%.2f",pt*.7)).append("pt * var(--scale));");
            Color4Byte c=cs.getCharColor();if(c!=null&&c.getValue()!=0)s.append("color:").append(color(c)).append(';');
            if(!blank(cs.getShadeColor()))s.append("background:").append(color(cs.getShadeColor())).append(';');
            int space=cs.getCharSpaces().getHangul();if(space!=0&&Math.abs(space)<=50)s.append(String.format(Locale.US,"letter-spacing:%.3fem;",space/100.0));
            int ratio=cs.getRatios().getHangul();if(ratio>0&&ratio<100)s.append(String.format(Locale.US,"letter-spacing:%.3fem;",(space-(100-ratio)*0.25)/100.0));
            return s.toString();
        });
    }

    private boolean lineSpace2(){return h.getFileHeader().getVersion().isOver(5,0,2,4);}
    private String paraStyle(int id){
        return paraCss.computeIfAbsent(id,k->{
            if(k<0||k>=info.getParaShapeList().size())return "";
            ParaShape ps=info.getParaShapeList().get(k);StringBuilder s=new StringBuilder();
            Alignment a=ps.getProperty1().getAlignment();
            if(a==Alignment.Left)s.append("text-align:left;");else if(a==Alignment.Right)s.append("text-align:right;");else if(a==Alignment.Center)s.append("text-align:center;");
            else if(a==Alignment.Distribute)s.append("text-align:justify;text-align-last:justify;");else s.append("text-align:justify;");
            int indent=ps.getIndent();String left=len(ps.getLeftMargin());
            if(indent<0){s.append("padding-left:calc(").append(left).append(" + ").append(len(-indent)).append(");text-indent:calc(-1 * ").append(len(-indent)).append(");");}
            else{s.append("padding-left:").append(left).append(';');if(indent>0)s.append("text-indent:").append(len(indent)).append(';');}
            s.append("padding-right:").append(len(ps.getRightMargin())).append(';');
            s.append("margin:").append(len(ps.getTopParaSpace())).append(" 0 ").append(len(ps.getBottomParaSpace())).append(" 0;");
            long v=lineSpace2()?ps.getLineSpace2():ps.getLineSpace();LineSpaceSort sort=ps.getProperty1().getLineSpaceSort();
            if(sort==LineSpaceSort.RatioForLetter){if(v>=50&&v<=500)s.append(String.format(Locale.US,"line-height:%.2f;",v/100.0));}
            else if(sort==LineSpaceSort.FixedValue||sort==LineSpaceSort.AtLeast){if(v>0)s.append("line-height:").append(px(v/2.0)).append("px;");}
            else if(v>0)s.append("line-height:calc(1.15em + ").append(px(v/2.0)).append("px);");
            if(ps.getProperty1().isSplitPageBeforePara())s.append("--break:1;");
            return s.toString();
        });
    }

    /** 개요 문단이면 수준(1~7), 아니면 0 — 목차에 쓴다 */
    private int outlineLevel(int id){
        if(id<0||id>=info.getParaShapeList().size())return 0;ParaShape ps=info.getParaShapeList().get(id);
        return ps.getProperty1().getParaHeadShape()==ParaHeadShape.Outline?Math.max(0,Math.min(6,ps.getProperty1().getParaLevel()))+1:0;
    }
    /** 문단 머리(개요 번호·문단 번호·글머리표) */
    private String head(int paraShapeId,int shape){
        if(paraShapeId<0||paraShapeId>=info.getParaShapeList().size())return "";
        ParaShape ps=info.getParaShapeList().get(paraShapeId);ParaHeadShape kind=ps.getProperty1().getParaHeadShape();
        if(kind==null||kind==ParaHeadShape.None)return "";
        int level=Math.max(0,Math.min(6,ps.getProperty1().getParaLevel()));
        try{
            if(kind==ParaHeadShape.Bullet){
                int id=ps.getParaHeadId();if(id<1||id>info.getBulletList().size())return "";
                Bullet bl=info.getBulletList().get(id-1);String ch=bl.getBulletChar()==null?"":bl.getBulletChar().toUTF16LEString();
                return ch.isEmpty()?"":headSpan(bullet(ch),bl.getParagraphHeadInfo(),shape);
            }
            int id=kind==ParaHeadShape.Outline?outlineId:ps.getParaHeadId();if(id<1||id>info.getNumberingList().size())return "";
            Numbering n=info.getNumberingList().get(id-1);int[] c=counters.computeIfAbsent(id,k->new int[10]);
            LevelNumbering ln=n.getLevelNumbering(level+1);
            long start=ln.getStartNumber()>0?ln.getStartNumber():(level==0&&n.getStartNumber()>0?n.getStartNumber():1);
            c[level]=c[level]==0?(int)start:c[level]+1;for(int i=level+1;i<c.length;i++)c[i]=0;
            String fmt=ln.getNumberFormat()==null?"":ln.getNumberFormat().toUTF16LEString();if(fmt.isEmpty())return "";
            StringBuilder out=new StringBuilder();
            for(int i=0;i<fmt.length();i++){
                char ch=fmt.charAt(i);
                if(ch=='^'&&i+1<fmt.length()&&Character.isDigit(fmt.charAt(i+1))){int lv=fmt.charAt(++i)-'1';if(lv<0||lv>6)continue;int value=c[lv]==0?1:c[lv];
                    ParagraphNumberFormat f=n.getLevelNumbering(lv+1).getParagraphHeadInfo().getProperty().getParagraphNumberFormat();out.append(number(value,f));}
                else if(ch!=0)out.append(ch);
            }
            return headSpan(out.toString(),ln.getParagraphHeadInfo(),shape);
        }catch(Exception e){return "";}
    }
    private String headSpan(String text,ParagraphHeadInfo hi,int shape){
        int cs=hi==null?-1:(int)hi.getCharShapeID();String st=cs>=0&&cs<info.getCharShapeList().size()&&cs!=0xffffffffL?charStyle(cs):charStyle(shape);
        return "<span class='head' style=\""+st+"\">"+OfficeReader.escape(text)+"\u00a0</span>";
    }
    /** 기호 글꼴(Wingdings 등) 전용 글자를 일반 글머리표로 바꾼다 */
    static String bullet(String ch){
        StringBuilder b=new StringBuilder();
        for(char c:ch.toCharArray()){
            if(c<0xe000||c>0xf8ff){b.append(c);continue;}
            switch(c&0xff){case 0xa7:case 0x6e:b.append('■');break;case 0xa8:case 0x71:b.append('□');break;case 0x6c:case 0x9f:b.append('●');break;case 0xa1:case 0x6d:b.append('○');break;case 0x75:case 0x76:b.append('◆');break;case 0xd8:case 0xe0:b.append('➢');break;case 0xfc:b.append('✓');break;case 0x2d:b.append('-');break;default:b.append('•');}
        }
        return b.toString();
    }
    static String number(int n,ParagraphNumberFormat f){
        if(f==null||n<1)return String.valueOf(n);
        switch(f){
            case CircledNumber:return n<=20?String.valueOf((char)(0x2460+n-1)):String.valueOf(n);
            case UppercaseRomanNumber:return roman(n);
            case LowercaseRomanNumber:return roman(n).toLowerCase(Locale.ROOT);
            case UppercaseAlphabet:return String.valueOf((char)('A'+(n-1)%26));
            case LowercaseAlphabet:return String.valueOf((char)('a'+(n-1)%26));
            case CircledUppercaseAlphabet:return String.valueOf((char)(0x24b6+(n-1)%26));
            case CircledLowercaseAlphabet:return String.valueOf((char)(0x24d0+(n-1)%26));
            case Hangul:return String.valueOf("가나다라마바사아자차카타파하".charAt((n-1)%14));
            case CircledHangul:return String.valueOf((char)(0x326e+(n-1)%14));
            case HangulJamo:return String.valueOf("ㄱㄴㄷㄹㅁㅂㅅㅇㅈㅊㅋㅌㅍㅎ".charAt((n-1)%14));
            case CircledHangulJamo:return String.valueOf((char)(0x3260+(n-1)%14));
            case HangulNumber:return n<=10?String.valueOf("일이삼사오육칠팔구십".charAt(n-1)):String.valueOf(n);
            case HanjaNumber:return n<=10?String.valueOf("一二三四五六七八九十".charAt(n-1)):String.valueOf(n);
            case CircledHanjaNumber:return n<=10?String.valueOf((char)(0x3280+n-1)):String.valueOf(n);
            default:return String.valueOf(n);
        }
    }
    private static String roman(int n){if(n>3999)return String.valueOf(n);int[] v={1000,900,500,400,100,90,50,40,10,9,5,4,1};String[] r={"M","CM","D","CD","C","XC","L","XL","X","IX","V","IV","I"};StringBuilder b=new StringBuilder();for(int i=0;i<v.length;i++)while(n>=v[i]){b.append(r[i]);n-=v[i];}return b.toString();}

    private String list(ParagraphList l,String keyPrefix){
        if(l==null)return "";StringBuilder b=new StringBuilder();
        for(int i=0;i<l.getParagraphCount();i++)b.append(paragraph(l.getParagraph(i),keyPrefix==null?null:keyPrefix+".p"+i,false));
        return b.toString();
    }

    /** 편집해도 안전한 문단인지: 글자·탭·줄바꿈·보이지 않는 조판 부호만 있을 때 */
    static boolean editableParagraph(Paragraph p){
        if(p.getText()==null)return true;int ci=0;List<Control> controls=p.getControlList();
        for(HWPChar ch:p.getText().getCharList()){
            HWPCharType t=ch.getType();int code=ch.getCode();
            if(t==HWPCharType.Normal)continue;
            if(t==HWPCharType.ControlChar){if(code==10||code==13||code==24||code==30||code==31)continue;return false;}
            if(t==HWPCharType.ControlInline){if(code==9)continue;return false;}
            if(t==HWPCharType.ControlExtend){Control c=controls!=null&&ci<controls.size()?controls.get(ci):null;ci++;if(c==null||!invisible(c))return false;}
        }
        return true;
    }
    static boolean invisible(Control c){ControlType t=c.getType();return t==ControlType.SectionDefine||t==ControlType.ColumnDefine||t==ControlType.PageHide||t==ControlType.PageNumberPosition||t==ControlType.PageOddEvenAdjust||t==ControlType.Bookmark||t==ControlType.IndexMark||t==ControlType.NewNumber||t==ControlType.Header||t==ControlType.Footer;}

    /** 한 줄 정보: 시작 위치(WCHAR), 줄 간격 포함 높이(HWPUNIT), 쪽의 첫 줄 여부 */
    private static final class Line{final long start;final int pitch,y;boolean pageStart;Line(long s,int h,int y,boolean p){start=s;pitch=h;this.y=y;pageStart=p;}}
    /** 한글이 저장해 둔 줄 배치(줄 시작 위치·높이·쪽 첫 줄). 없으면 빈 목록 */
    private static List<Line> lines(Paragraph p){
        if(p.getLineSeg()==null)return Collections.emptyList();
        List<LineSegItem> segs=p.getLineSeg().getLineSegItemList();if(segs==null||segs.isEmpty())return Collections.emptyList();
        boolean flagged=false;for(LineSegItem s:segs)if(s.getTag().getFirstSegmentAtLine()){flagged=true;break;}
        List<Line> out=new ArrayList<>();long last=-1;
        for(LineSegItem s:segs){
            if(flagged&&!s.getTag().getFirstSegmentAtLine())continue;
            long st=s.getTextStartPosition();if(st<=last)continue;last=st;
            out.add(new Line(st,s.getLineHeight()+s.getLineSpace(),s.getLineVerticalPosition(),s.getTag().isFirstLineAtPage()));
        }
        if(!out.isEmpty()&&out.get(0).start!=0)return Collections.emptyList();
        return out;
    }

    private String paragraph(Paragraph p,String key,boolean first){
        if(depth>12)return "";depth++;
        try{
            StringBuilder b=new StringBuilder();boolean broke=false;
            if(!first&&depth==1&&p.getHeader()!=null&&(p.getHeader().getDivideSort().isDividePage()||p.getHeader().getDivideSort().isDivideSection())){b.append(OfficeReader.BREAK);broke=true;}
            String ps=paraStyle(p.getHeader()==null?-1:p.getHeader().getParaShapeId());
            if(!first&&!broke&&depth==1&&ps.contains("--break:1")){b.append(OfficeReader.BREAK);broke=true;}
            List<Line> lines=lines(p);boolean lined=!lines.isEmpty();
            boolean body=depth==1&&!margins;
            if(body){paragraphs++;if(lined)linedParagraphs++;
                // 한글은 쪽의 첫 줄 표시를 거의 쓰지 않는다. 세로 위치가 되돌아가면 새 쪽이다(다단 구역 제외)
                for(Line l:lines){if(!multiColumn&&lastY>=0&&l.y<lastY-50)l.pageStart=true;lastY=l.y;}}
            if(lined&&body&&!first&&!broke&&lines.get(0).pageStart){b.append(AUTO_BREAK);autoParaBreaks++;pendingAutoBreak=true;}
            List<CharPositionShapeIdPair> shapes=p.getCharShape()==null?Collections.emptyList():p.getCharShape().getPositonShapeIdPairList();
            int firstShape=shapes.isEmpty()?-1:(int)shapes.get(0).getShapeId();
            boolean canEdit=key!=null&&editableParagraph(p);
            int level=outlineLevel(p.getHeader()==null?-1:p.getHeader().getParaShapeId());
            String justify=ps.contains("text-align-last:justify")?" jd":ps.contains("text-align:justify")?" j":"";
            b.append("<div class='p hp").append(lined?" lined"+justify:"").append("'").append(canEdit?" data-k='"+key+"'":"").append(level>0&&depth==1?" data-h='"+level+"' data-hid='h"+(headings++)+"'":"").append(" style=\"").append(ps.replace("--break:1;","")).append(charStyle(firstShape)).append("\">");
            StringBuilder out=lined?new StringBuilder():b;int li=0;boolean objectInLine=false;
            if(p.getHeader()!=null)out.append(head(p.getHeader().getParaShapeId(),firstShape));
            List<HWPChar> chars=p.getText()==null?Collections.emptyList():p.getText().getCharList();
            List<Control> controls=p.getControlList()==null?Collections.emptyList():p.getControlList();
            int offset=0,si=0,ci=0,active=firstShape;StringBuilder run=new StringBuilder();
            for(HWPChar ch:chars){
                if(lined&&li+1<lines.size()&&lines.get(li+1).start<=offset){
                    flush(out,run,active);closeLine(b,out,lines.get(li),li==0,false,objectInLine);if(body)recordBodyLine();objectInLine=false;li++;
                    while(li+1<lines.size()&&lines.get(li+1).start<=offset)li++;
                    if(body&&lines.get(li).pageStart){b.append(LINE_BREAK);autoLineBreaks++;pendingAutoBreak=true;}
                }
                while(si<shapes.size()&&shapes.get(si).getPosition()<=offset){int next=(int)shapes.get(si++).getShapeId();if(next!=active){flush(out,run,active);active=next;}}
                int code=ch.getCode();HWPCharType t=ch.getType();
                if(t==HWPCharType.Normal)run.append((char)code);
                else if(t==HWPCharType.ControlChar){if(code==10)run.append('\n');else if(code==24)run.append('-');else if(code==30||code==31)run.append('\u00a0');}
                else if(t==HWPCharType.ControlInline){if(code==9)run.append('\t');}
                else if(t==HWPCharType.ControlExtend&&ci<controls.size()){
                    Control c=controls.get(ci);String inner=control(c,key==null?null:key+".c"+ci,active);ci++;
                    if(!inner.isEmpty()){flush(out,run,active);out.append(inner);objectInLine=true;}
                }
                offset+=Math.max(1,ch.getCharSize());
            }
            flush(out,run,active);
            if(lined){closeLine(b,out,lines.get(li),li==0,true,objectInLine);if(body)recordBodyLine();}
            return b.append("</div>").toString();
        }finally{depth--;}
    }
    /** 한 줄을 감싼다. 표·그림이 든 줄은 높이를 정하지 않는다 */
    private void closeLine(StringBuilder b,StringBuilder line,Line l,boolean first,boolean last,boolean object){
        b.append("<span class='ln").append(first?" first":"").append(last?" last":"").append("'");
        if(!object&&l.pitch>0&&l.pitch<200000)b.append(" style='line-height:").append(px(l.pitch)).append("px'");
        b.append(">").append(line).append("</span>");line.setLength(0);
    }
    private void flush(StringBuilder b,StringBuilder run,int shape){
        if(run.length()==0)return;
        String text=OfficeReader.escape(run.toString()).replace("\n","<br>");run.setLength(0);
        b.append("<span style=\"").append(charStyle(shape)).append("\">").append(text).append("</span>");
    }

    private String control(Control c,String key,int shape){
        if(c instanceof ControlTable)return table((ControlTable)c,key);
        if(c instanceof ControlPicture)return picture((ControlPicture)c);
        if(c instanceof ControlRectangle&&((ControlRectangle)c).getTextBox()!=null)return textBox((ControlRectangle)c);
        if(c instanceof ControlEquation){ControlEquation e=(ControlEquation)c;String s=e.getEQEdit()==null||e.getEQEdit().getScript()==null?"":e.getEQEdit().getScript().toUTF16LEString();return s.isEmpty()?"":"<span class='eq'>"+OfficeReader.escape(s)+"</span>";}
        if(c instanceof ControlAutoNumber){ControlAutoNumber n=(ControlAutoNumber)c;if(n.getHeader().getProperty().getNumberSort()==NumberSort.Page){pageNumbers=true;return "<span class='pgno' style=\""+charStyle(shape)+"\">#</span>";}return "";}
        if(c instanceof GsoControl){CtrlHeaderGso hd=((GsoControl)c).getHeader();return hd==null?"":"<span class='shape' style='display:inline-block;width:"+px(hd.getWidth())+"px;height:"+px(hd.getHeight())+"px'></span>";}
        return "";
    }

    private String place(CtrlHeaderGso hd,String inner,boolean block){
        GsoHeaderProperty pr=hd.getProperty();
        if(pr.isLikeWord())return "<span style='display:inline-block;vertical-align:bottom;text-indent:0'>"+inner+"</span>";
        RelativeArrange arrange=pr.getHorzRelativeArrange();String ml,mr;
        if(arrange==RelativeArrange.Center){ml="auto";mr="auto";}else if(arrange==RelativeArrange.BottomOrRight){ml="auto";mr="0";}else{long x=hd.getxOffset();if(pr.getHorzRelTo()==HorzRelTo.Paper)x-=leftEdge;if(contentWidth>0)x=Math.min(x,contentWidth-hd.getWidth());ml=px(Math.max(0,x))+"px";mr="0";}
        String flow=pr.getTextFlowMethod()==TextFlowMethod.FitWithText?(arrange==RelativeArrange.BottomOrRight?"float:right;margin-left:8px;":"float:left;margin-right:8px;"):"";
        return "<div class='gso' style='display:table;text-indent:0;margin:"+px(hd.getOutterMarginTop())+"px "+mr+" "+px(hd.getOutterMarginBottom())+"px "+ml+";"+flow+"'>"+inner+"</div>";
    }

    private String table(ControlTable t,String key){
        CtrlHeaderGso hd=t.getHeader();StringBuilder b=new StringBuilder();
        b.append("<table class='ht' style='border-collapse:collapse;table-layout:fixed;").append(hd!=null&&hd.getWidth()>0?"width:"+px(hd.getWidth())+"px;":"").append("'>");
        List<Row> rows=t.getRowList();
        for(int r=0;r<rows.size();r++){
            b.append("<tr>");List<Cell> cells=rows.get(r).getCellList();
            for(int c=0;c<cells.size();c++){
                Cell cell=cells.get(c);ListHeaderForCell lh=cell.getListHeader();
                int cs=Math.max(1,Math.min(100,lh.getColSpan())),rs=Math.max(1,Math.min(100,lh.getRowSpan()));
                StringBuilder st=new StringBuilder();
                if(lh.getWidth()>0)st.append("width:").append(String.format(Locale.US,"%.2fpt",lh.getWidth()/100.0)).append(';');
                if(lh.getHeight()>0)st.append("height:").append(px(lh.getHeight())).append("px;");
                st.append("padding:").append(px(lh.getTopMargin())).append("px ").append(px(lh.getRightMargin())).append("px ").append(px(lh.getBottomMargin())).append("px ").append(px(lh.getLeftMargin())).append("px;");
                TextVerticalAlignment va=lh.getProperty().getTextVerticalAlignment();
                st.append("vertical-align:").append(va==TextVerticalAlignment.Center?"middle":va==TextVerticalAlignment.Bottom?"bottom":"top").append(';');
                st.append(borderFill(lh.getBorderFillId()));
                b.append("<td colspan='").append(cs).append("' rowspan='").append(rs).append("' style=\"").append(st).append("\">");
                depth++;try{b.append(list(cell.getParagraphList(),key==null?null:key+"."+r+"."+c));}finally{depth--;}
                b.append("</td>");
            }
            b.append("</tr>");
        }
        b.append("</table>");
        return hd==null?b.toString():place(hd,b.toString(),true);
    }

    private String borderFill(int id){
        List<BorderFill> l=info.getBorderFillList();if(id<1||id>l.size())return "border:1px solid #000;";
        BorderFill bf=l.get(id-1);StringBuilder s=new StringBuilder();
        s.append("border-left:").append(edge(bf.getLeftBorder())).append(";border-right:").append(edge(bf.getRightBorder())).append(";border-top:").append(edge(bf.getTopBorder())).append(";border-bottom:").append(edge(bf.getBottomBorder())).append(';');
        FillInfo fill=bf.getFillInfo();if(fill!=null&&fill.getType()!=null&&fill.getType().hasPatternFill()&&fill.getPatternFill()!=null&&!blank(fill.getPatternFill().getBackColor()))s.append("background:").append(color(fill.getPatternFill().getBackColor())).append(';');
        return s.toString();
    }
    private static String edge(EachBorder e){
        if(e==null||e.getType()==null||e.getType()==BorderType.None)return "none";
        double mm=0.12;try{String n=e.getThickness().name().substring(2).replace('_','.');mm=Double.parseDouble(n);}catch(Exception ignored){}
        double w=Math.max(1,Math.round(mm*3.78*10)/10.0);BorderType t=e.getType();
        String style=t==BorderType.Dash||t==BorderType.LongDash||t==BorderType.DashDot||t==BorderType.DashDotDot?"dashed":t==BorderType.Dot||t==BorderType.CircleDot?"dotted":t==BorderType.Double||t==BorderType.ThinThick||t==BorderType.ThickThin||t==BorderType.ThinThickThin?"double":"solid";
        if(style.equals("double"))w=Math.max(3,w);
        return String.format(Locale.US,"%.1fpx %s %s",w,style,e.getColor()==null?"#000":color(e.getColor()));
    }

    private String picture(ControlPicture c){
        CtrlHeaderGso hd=c.getHeader();if(hd==null)return "";
        String size="width:"+px(hd.getWidth())+"px;height:"+px(hd.getHeight())+"px;";
        String img=null;
        try{
            int id=c.getShapeComponentPicture().getPictureInfo().getBinItemID();BinData bd=null;
            for(BinData x:info.getBinDataList())if(x.getBinDataID()==id){bd=x;break;}
            if(bd==null&&id>=1&&id<=info.getBinDataList().size())bd=info.getBinDataList().get(id-1);
            if(bd!=null){
                String ext=bd.getExtensionForEmbedding()==null?"":bd.getExtensionForEmbedding().toLowerCase(Locale.ROOT);
                String name=String.format("BIN%04X.%s",bd.getBinDataID(),ext);
                for(EmbeddedBinaryData e:h.getBinData().getEmbeddedBinaryDataList()){
                    if(!e.getName().equalsIgnoreCase(name))continue;byte[] data=e.getData();String mime=mime(ext,data);
                    if(data!=null&&mime!=null&&imageBytes+data.length<=IMAGE_BUDGET){imageBytes+=data.length;img="<img alt='' src='data:"+mime+";base64,"+Base64.getEncoder().encodeToString(data)+"' style='display:block;"+size+"'>";}
                    break;
                }
            }
        }catch(Exception ignored){}
        if(img==null)img="<span class='noimg' style='display:block;"+size+"'>"+L.t("그림")+"</span>";
        return place(hd,img,true);
    }
    static String mime(String ext,byte[] d){
        if(d!=null&&d.length>8){
            if((d[0]&255)==0x89&&d[1]=='P'&&d[2]=='N')return "image/png";
            if((d[0]&255)==0xff&&(d[1]&255)==0xd8)return "image/jpeg";
            if(d[0]=='G'&&d[1]=='I'&&d[2]=='F')return "image/gif";
            if(d[0]=='B'&&d[1]=='M')return "image/bmp";
        }
        switch(ext){case "png":return "image/png";case "jpg":case "jpeg":return "image/jpeg";case "gif":return "image/gif";case "bmp":return "image/bmp";default:return null;}
    }

    private String textBox(ControlRectangle r){
        CtrlHeaderGso hd=r.getHeader();if(hd==null)return "";
        String inner="<div class='tbox' style='box-sizing:border-box;width:"+px(hd.getWidth())+"px;min-height:"+px(hd.getHeight())+"px;border:1px solid currentColor;padding:4px 6px'>"+list(r.getTextBox().getParagraphList(),null)+"</div>";
        return place(hd,inner,true);
    }
}
