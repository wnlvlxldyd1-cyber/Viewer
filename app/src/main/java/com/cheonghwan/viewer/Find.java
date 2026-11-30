package com.cheonghwan.viewer;

import java.util.*;

/** 파일 찾기: 띄어쓰기 무시·초성 검색, 위치 분류, 기간 필터 */
final class Find {
    private Find(){}
    private static final char[] CHO={'ㄱ','ㄲ','ㄴ','ㄷ','ㄸ','ㄹ','ㅁ','ㅂ','ㅃ','ㅅ','ㅆ','ㅇ','ㅈ','ㅉ','ㅊ','ㅋ','ㅌ','ㅍ','ㅎ'};

    static boolean isCho(char c){return c>='ㄱ'&&c<='ㅎ'&&Arrays.binarySearch(CHO,c)>=0;}
    /** 한글 음절의 초성. 음절이 아니면 0 */
    static char cho(char c){return c>=0xAC00&&c<=0xD7A3?CHO[(c-0xAC00)/588]:0;}
    private static boolean same(char a,char q){
        if(a==q)return true;
        if(isCho(q))return cho(a)==q;
        return false;
    }
    /** 검색어가 맞는 범위 {시작, 끝}. 띄어쓰기는 무시하고, ㄱㄴㄷ 같은 초성은 그 초성으로 시작하는 글자와 맞춘다. 없으면 null */
    static int[] match(String text,String query){
        if(text==null||query==null)return null;
        StringBuilder q=new StringBuilder();for(char c:query.toCharArray())if(!Character.isWhitespace(c))q.append(Character.toLowerCase(c));
        if(q.length()==0)return null;
        int[] at=new int[text.length()];StringBuilder t=new StringBuilder();
        for(int i=0;i<text.length();i++){char c=text.charAt(i);if(Character.isWhitespace(c))continue;at[t.length()]=i;t.append(Character.toLowerCase(c));}
        int n=t.length(),m=q.length();
        outer:for(int i=0;i+m<=n;i++){for(int j=0;j<m;j++)if(!same(t.charAt(i+j),q.charAt(j)))continue outer;return new int[]{at[i],at[i+m-1]+1};}
        return null;
    }
    static boolean matches(String text,String query){return match(text,query)!=null;}

    /** 위치 분류 */
    static final int ANY=0,DOWNLOAD=1,KAKAO=2,DOCUMENTS=3,PICKED=4,OTHER=5;
    static int place(String where){
        if(where==null||where.isEmpty())return OTHER;
        if(where.startsWith(DocumentIndex.PICKED))return PICKED;
        String w=where.toLowerCase(Locale.ROOT);
        if(w.contains("kakaotalk")||w.contains("com.kakao.talk")||w.contains("카카오톡"))return KAKAO;
        if(w.contains("/download"))return DOWNLOAD;
        if(w.contains("/documents"))return DOCUMENTS;
        return OTHER;
    }

    /** 기간: 0 전체, 1 오늘, 2 이번 주, 3 이번 달, 4 올해 */
    static boolean inPeriod(long time,int period,long now){
        if(period<=0)return true;if(time<=0)return false;
        Calendar c=Calendar.getInstance();c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
        if(period==2){c.setFirstDayOfWeek(Calendar.MONDAY);int back=(c.get(Calendar.DAY_OF_WEEK)+5)%7;c.add(Calendar.DAY_OF_MONTH,-back);}
        else if(period==3)c.set(Calendar.DAY_OF_MONTH,1);
        else if(period==4)c.set(Calendar.DAY_OF_YEAR,1);
        return time>=c.getTimeInMillis();
    }

    /** 폴더 표시 이름: 마지막 폴더 이름 */
    static String folderName(String where,String storage,String picked){
        if(where==null||where.isEmpty())return "";
        if(where.startsWith(DocumentIndex.PICKED)){String rest=where.substring(DocumentIndex.PICKED.length());int i=rest.lastIndexOf('/');return rest.isEmpty()?picked:rest.substring(i+1);}
        String w=trim(where);int i=w.lastIndexOf('/');String n=i>=0?w.substring(i+1):w;return n.isEmpty()||n.equals("0")?storage:n;
    }
    /** 폴더 경로를 읽기 쉽게: /storage/emulated/0/Download/KakaoTalk → Download/KakaoTalk */
    static String folderPath(String where,String storage,String picked){
        if(where==null)return "";
        if(where.startsWith(DocumentIndex.PICKED))return picked+where.substring(DocumentIndex.PICKED.length());
        String w=trim(where);
        for(String root:new String[]{"/storage/emulated/0","/sdcard"})if(w.equals(root))return storage;else if(w.startsWith(root+"/"))return w.substring(root.length()+1);
        return w;
    }
    private static String trim(String w){while(w.length()>1&&w.endsWith("/"))w=w.substring(0,w.length()-1);return w;}
}
