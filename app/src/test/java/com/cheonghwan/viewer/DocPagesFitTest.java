package com.cheonghwan.viewer;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** 문서 쪽 화면: 한글 단어 단위 줄바꿈, 용지 폭을 넘는 표 처리, 화면 맞춤 배율 연결을 확인한다. */
public class DocPagesFitTest {
    private static String page(int fit) {
        return DocPages.html("<div class='p'>가로 문서 본문</div>", 100, 1.65f, 0, true, true, false, fit);
    }

    @Test
    public void koreanWordsAreNotSplitMidWord() {
        String html = page(0);
        assertTrue(html.contains("word-break:keep-all"));
        assertFalse(html.contains("overflow-wrap:anywhere"));
    }

    @Test
    public void fitModeReachesThePage() {
        assertTrue(page(0).contains("viewerFit(0)"));
        assertTrue(page(2).contains("viewerFit(2)"));
    }

    @Test
    public void pagesAreLaidOutAtDeviceWidth() {
        String html = page(0);
        assertTrue(html.contains("content='width=device-width,initial-scale=1'"));
        assertTrue(html.contains("--fit:1"));
    }

    @Test
    public void wideTablesAreClampedToTheSheet() {
        String html = page(0);
        assertTrue(html.contains("function availWidth()"));
        assertTrue(html.contains("t.style.maxWidth='100%'"));
    }
}
