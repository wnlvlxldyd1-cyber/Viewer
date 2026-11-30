package com.cheonghwan.viewer;

import kr.dogfoot.hwplib.object.HWPFile;
import kr.dogfoot.hwplib.object.bodytext.Section;
import kr.dogfoot.hwplib.object.bodytext.control.Control;
import kr.dogfoot.hwplib.object.bodytext.control.ControlTable;
import kr.dogfoot.hwplib.object.bodytext.control.table.Cell;
import kr.dogfoot.hwplib.object.bodytext.control.table.Row;
import kr.dogfoot.hwplib.object.bodytext.paragraph.Paragraph;
import kr.dogfoot.hwplib.object.bodytext.paragraph.charshape.CharPositionShapeIdPair;
import kr.dogfoot.hwplib.object.bodytext.paragraph.text.*;
import kr.dogfoot.hwplib.reader.HWPReader;
import kr.dogfoot.hwplib.tool.blankfilemaker.BlankFileMaker;
import kr.dogfoot.hwplib.writer.HWPWriter;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.*;

/**
 * 한글(HWP) 문단 글자를 바꿔 저장한다.
 * 키는 HwpView가 붙인 data-k와 같다: s{구역}.p{문단}[.c{컨트롤}.{행}.{칸}.p{문단}]...
 * 바뀌지 않은 앞뒤 글자의 글자 모양은 그대로 두고, 바뀐 부분은 바로 앞 글자 모양을 따른다.
 */
final class HwpEdit {
    private HwpEdit(){}

    static int apply(File src,Map<String,String> edits,OutputStream out)throws Exception{
        HWPFile h=HWPReader.fromFile(src.getAbsolutePath());
        if(h==null)throw new IOException(L.t("한글 문서를 읽을 수 없습니다."));
        if(h.getFileHeader().isDistribution())throw new IOException(L.t("배포용 문서는 편집할 수 없어요."));
        int n=0;
        for(Map.Entry<String,String> e:edits.entrySet()){
            Paragraph p=find(h,e.getKey());
            if(p==null)throw new IOException(L.t("바꿀 문단을 찾지 못했어요: ")+e.getKey());
            if(!HwpView.editableParagraph(p))throw new IOException(L.t("표·그림이 들어 있는 문단은 바꿀 수 없어요."));
            setText(p,e.getValue());n++;
        }
        // hwplib은 Scripts 저장소를 늘 만들기 때문에, 원본에 스크립트가 없으면 빈 스크립트를 채워야 다시 열린다.
        if(h.getScripts().getDefaultJScript()==null||h.getScripts().getJScriptVersion()==null)h.getScripts().copy(BlankFileMaker.make().getScripts());
        HWPWriter.toStream(h,out);
        return n;
    }

    static Paragraph find(HWPFile h,String key){
        try{
            String[] t=key.split("\\.");if(t.length<2||!t[0].startsWith("s")||!t[1].startsWith("p"))return null;
            Section s=h.getBodyText().getSectionList().get(Integer.parseInt(t[0].substring(1)));
            Paragraph p=s.getParagraph(Integer.parseInt(t[1].substring(1)));
            for(int i=2;i<t.length;i+=4){
                if(i+3>=t.length||!t[i].startsWith("c")||!t[i+3].startsWith("p"))return null;
                Control c=p.getControlList().get(Integer.parseInt(t[i].substring(1)));
                if(!(c instanceof ControlTable))return null;
                Row row=((ControlTable)c).getRowList().get(Integer.parseInt(t[i+1]));
                Cell cell=row.getCellList().get(Integer.parseInt(t[i+2]));
                p=cell.getParagraphList().getParagraph(Integer.parseInt(t[i+3].substring(1)));
            }
            return p;
        }catch(RuntimeException e){return null;}
    }

    /** HwpView와 같은 규칙으로 보이는 글자열을 만든다(편집 비교용) */
    static String visible(Paragraph p){
        StringBuilder b=new StringBuilder();if(p.getText()==null)return "";
        for(HWPChar ch:p.getText().getCharList()){char c=charOf(ch);if(c!=0)b.append(c);}
        return b.toString();
    }
    private static char charOf(HWPChar ch){
        int code=ch.getCode();HWPCharType t=ch.getType();
        if(t==HWPCharType.Normal)return (char)code;
        if(t==HWPCharType.ControlChar){if(code==10)return '\n';if(code==24)return '-';if(code==30||code==31)return ' ';}
        if(t==HWPCharType.ControlInline&&code==9)return '\t';
        return 0;
    }

    static void setText(Paragraph p,String text)throws Exception{
        text=normalize(text);
        List<HWPChar> old=p.getText()==null?new ArrayList<>():new ArrayList<>(p.getText().getCharList());
        List<HWPChar> kept=new ArrayList<>();List<Long> keptOldPos=new ArrayList<>();
        HWPChar tab=null,end=null;StringBuilder oldText=new StringBuilder();List<Long> oldTextPos=new ArrayList<>();long pos=0;
        for(int i=0;i<old.size();i++){
            HWPChar ch=old.get(i);
            if(ch.getType()==HWPCharType.ControlChar&&ch.getCode()==13&&i==old.size()-1){end=ch;break;}
            if(ch.getType()==HWPCharType.ControlExtend){kept.add(ch);keptOldPos.add(pos);}
            else{char c=charOf(ch);if(c!=0){oldText.append(c);oldTextPos.add(pos);}if(c=='\t'&&tab==null)tab=ch;}
            pos+=Math.max(1,ch.getCharSize());
        }
        long oldEndPos=pos;
        String before=oldText.toString();
        if(before.equals(text))return;

        List<HWPChar> fresh=new ArrayList<>(kept);long ctrlBlock=0;for(HWPChar k:kept)ctrlBlock+=Math.max(1,k.getCharSize());
        long[] newPos=new long[text.length()+1];long at=ctrlBlock;
        for(int j=0;j<text.length();j++){
            newPos[j]=at;char c=text.charAt(j);HWPChar made;
            if(c=='\n')made=new HWPCharControlChar(10);
            else if(c=='\t')made=tab!=null?tab.clone():newTab();
            else{HWPCharNormal n=new HWPCharNormal();n.setCode(c);made=n;}
            fresh.add(made);at+=Math.max(1,made.getCharSize());
        }
        newPos[text.length()]=at;
        boolean empty=fresh.isEmpty();
        if(!empty)fresh.add(end!=null?end:new HWPCharControlChar(13));

        int lenOld=before.length(),lenNew=text.length(),a=0;
        while(a<lenOld&&a<lenNew&&before.charAt(a)==text.charAt(a))a++;
        int b=0;while(b<lenOld-a&&b<lenNew-a&&before.charAt(lenOld-1-b)==text.charAt(lenNew-1-b))b++;

        TreeMap<Long,Long> shapes=new TreeMap<>();
        List<CharPositionShapeIdPair> pairs=p.getCharShape()==null?Collections.emptyList():p.getCharShape().getPositonShapeIdPairList();
        for(CharPositionShapeIdPair pair:pairs){
            long P=pair.getPosition(),mapped;int k=keptOldPos.indexOf(P);
            if(k>=0){mapped=0;for(int x=0;x<k;x++)mapped+=Math.max(1,kept.get(x).getCharSize());}
            else{
                int i=0;while(i<oldTextPos.size()&&oldTextPos.get(i)<P)i++;
                if(i>=lenOld)mapped=P>=oldEndPos?newPos[lenNew]:newPos[lenNew];
                else{int j=i<a?i:i>=lenOld-b?i+(lenNew-lenOld):a;mapped=newPos[Math.max(0,Math.min(lenNew,j))];}
            }
            shapes.put(mapped,pair.getShapeId());
        }
        if(shapes.isEmpty())shapes.put(0L,0L);
        if(shapes.firstKey()!=0L){long id=shapes.firstEntry().getValue();shapes.remove(shapes.firstKey());shapes.put(0L,id);}
        long limit=newPos[lenNew];shapes.keySet().removeIf(x->x>limit||(x==limit&&x!=0));
        if(shapes.isEmpty())shapes.put(0L,pairs.isEmpty()?0L:pairs.get(0).getShapeId());

        if(empty){if(p.getText()!=null)p.deleteText();}
        else{if(p.getText()==null)p.createText();p.getText().getCharList().clear();p.getText().getCharList().addAll(fresh);}
        if(p.getCharShape()==null)p.createCharShape();
        p.getCharShape().getPositonShapeIdPairList().clear();
        for(Map.Entry<Long,Long> e:shapes.entrySet())p.getCharShape().getPositonShapeIdPairList().add(new CharPositionShapeIdPair(e.getKey(),e.getValue()));
        p.deleteLineSeg();
        if(p.getRangeTag()!=null)p.deleteRangeTag();
    }
    private static HWPChar newTab()throws Exception{HWPCharControlInline t=new HWPCharControlInline();t.setCode(9);t.setAddition(new byte[12]);return t;}
    static String normalize(String s){
        if(s==null)return "";s=s.replace("\r\n","\n").replace('\r','\n').replace(' ',' ');
        while(s.endsWith("\n"))s=s.substring(0,s.length()-1);
        return s;
    }
}
