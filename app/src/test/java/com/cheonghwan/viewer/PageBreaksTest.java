package com.cheonghwan.viewer;

import org.junit.Test;
import static org.junit.Assert.*;

public class PageBreaksTest {
    private static final String B=PageBreaks.BREAK;
    @Test public void breakMatchesOfficeReaderBreak(){
        assertEquals(OfficeReader.BREAK,PageBreaks.BREAK);
    }
    @Test public void singleBreakIsKept(){
        String in="<div class='p'>가</div>"+B+"<div class='p'>나</div>";
        assertEquals(in,PageBreaks.tidy(in));
    }
    @Test public void repeatedBreaksCollapse(){
        String in="<div class='p'>가</div>"+B+B+B+"<div class='p'>나</div>";
        assertEquals("<div class='p'>가</div>"+B+"<div class='p'>나</div>",PageBreaks.tidy(in));
    }
    @Test public void separatedRepeatsCollapse(){
        String in="<div class='p'>가</div>"+B+"\n"+B+"\n"+B+"<div class='p'>나</div>";
        assertEquals("<div class='p'>가</div>"+B+"<div class='p'>나</div>",PageBreaks.tidy(in));
    }
    @Test public void leadingAndTrailingBreaksAreDropped(){
        assertEquals("<div class='p'>가</div>",PageBreaks.tidy(B+"<div class='p'>가</div>"+B));
    }
    @Test public void emptyBodyStaysEmpty(){assertEquals("",PageBreaks.tidy(B+B));}
}
