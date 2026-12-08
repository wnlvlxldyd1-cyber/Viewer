package com.cheonghwan.viewer;

/** Display geometry is independent of the render bitmap memory limit. */
final class PdfGeometry {
    final int width,height,bitmapWidth,bitmapHeight;
    private PdfGeometry(int w,int h,int bw,int bh){width=w;height=h;bitmapWidth=bw;bitmapHeight=bh;}
    static PdfGeometry of(int sourceWidth,int sourceHeight,double targetWidth){
        double ratio=Math.max(1,sourceHeight)/(double)Math.max(1,sourceWidth);
        int w=(int)Math.max(1,Math.min(16000,Math.round(targetWidth)));
        int h=(int)Math.max(1,Math.min(100000,Math.round(w*ratio)));
        double scale=Math.min(1,Math.min(2400d/w,Math.min(16000d/h,Math.sqrt(5000000d/((long)w*h)))));
        int bw=Math.max(1,(int)Math.floor(w*scale)),bh=Math.max(1,(int)Math.floor(h*scale));
        return new PdfGeometry(w,h,bw,bh);
    }
}
