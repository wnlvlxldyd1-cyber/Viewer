package com.cheonghwan.viewer;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;

/** Narrow visible rail with a larger touch target; tap or drag to seek. */
final class FastScrollRail extends View {
    interface Listener {void seek(float fraction);}
    private final Listener listener;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private float fraction;
    private boolean dragging,enabled;
    FastScrollRail(Context context,Listener listener){
        super(context);this.listener=listener;density=getResources().getDisplayMetrics().density;
        setContentDescription("빠른 스크롤");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);setFocusable(true);setClickable(true);
    }
    void update(int position,int range){
        enabled=range>0;setVisibility(enabled?VISIBLE:INVISIBLE);
        if(!dragging)fraction=range>0?Math.max(0,Math.min(1,position/(float)range)):0;
        invalidate();
    }
    private float thumb(){return Math.min(getHeight(),44*density);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);if(!enabled)return;
        float center=getWidth()-10*density, t=thumb(), y=(getHeight()-t)*fraction;
        paint.setColor(0x33718b85);c.drawRoundRect(center-2*density,0,center+2*density,getHeight(),2*density,2*density,paint);
        paint.setColor(dragging?0xff174b49:0xcc718b85);c.drawRoundRect(center-4*density,y,center+4*density,y+t,4*density,4*density,paint);
    }
    private void seek(float f){fraction=Math.max(0,Math.min(1,f));listener.seek(fraction);invalidate();}
    @Override public boolean onTouchEvent(android.view.MotionEvent event){
        if(!enabled)return false;
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:dragging=true;getParent().requestDisallowInterceptTouchEvent(true);break;
            case MotionEvent.ACTION_MOVE:break;
            case MotionEvent.ACTION_UP:dragging=false;getParent().requestDisallowInterceptTouchEvent(false);performClick();break;
            case MotionEvent.ACTION_CANCEL:dragging=false;getParent().requestDisallowInterceptTouchEvent(false);invalidate();return true;
            default:return true;
        }
        seek((event.getY()-thumb()/2)/Math.max(1,getHeight()-thumb()));return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
        super.onInitializeAccessibilityNodeInfo(info);info.setClassName("android.widget.SeekBar");info.setRangeInfo(AccessibilityNodeInfo.RangeInfo.obtain(AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT,0,1,fraction));info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }
    @Override public boolean performAccessibilityAction(int action,android.os.Bundle args){
        if(enabled&&action==AccessibilityNodeInfo.ACTION_SCROLL_FORWARD){seek(fraction+0.1f);return true;}
        if(enabled&&action==AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD){seek(fraction-0.1f);return true;}
        return super.performAccessibilityAction(action,args);
    }
}
