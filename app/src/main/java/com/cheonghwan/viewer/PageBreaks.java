package com.cheonghwan.viewer;

/** 쪽 나눔 표시를 정리한다. 연속된 표시는 하나로 줄이고 문서 맨 앞·맨 뒤의 표시는 버린다. */
final class PageBreaks {
    static final String BREAK="<div class='pagebreak'></div>";
    static String tidy(String html){
        if(html==null)return "";
        String out=html;
        String pair=BREAK+"\n"+BREAK;
        while(out.contains(BREAK+BREAK)||out.contains(pair))out=out.replace(BREAK+BREAK,BREAK).replace(pair,BREAK);
        while(out.startsWith(BREAK))out=out.substring(BREAK.length()).trim();
        while(out.endsWith(BREAK))out=out.substring(0,out.length()-BREAK.length()).trim();
        return out;
    }
}
