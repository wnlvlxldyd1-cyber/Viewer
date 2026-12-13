package com.cheonghwan.viewer;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.*;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final String VERSION="2.0.4";
    private static final int PICK=101,FOLDER=102,STORAGE=103,SAVE_AS=104;
    private static final int RED=0xffff3b30,SWITCH_ON=0xff34c759;
    private static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);

    // iOS 스타일 색상 (palette()에서 라이트/다크에 맞춰 채움)
    private int cBg,cCard,cLabel,cSecondary,cSeparator,cFill,cAccent,cBar,cDesk,cSheet,cSheetCard,cSegment,cRipple;

    private LinearLayout root,bar,toolbar,controls,chipRow; private FrameLayout content; private TextView title,subtitle,status,sortButton; private WebView web; private PdfRenderer pdf; private ImageView image; private ScrollView vertical; private HorizontalScrollView horizontal;
    private final ExecutorService worker=Executors.newSingleThreadExecutor(); private volatile int generation; private int page,pageCount; private float zoom=1f; private boolean dark=false,busy=false,destroyed=false; private File current; private boolean currentTemporary=false; private Uri currentUri; private String name="",ext="",html=""; private Bitmap bitmap;
    private ListView pdfList; private volatile int pdfEpoch; private boolean continuous=true,fitPage=false,nightPdf=false,keepOn=false,full=false; private int textZoom=100; private boolean officePaged=true,tableFit=true,officeReady=false,scanning=false,viewerMode=false; private int officeCount=0,officePage=1,homeTab=0,homeType=0,homeSort=0,officeFit=0;
    private ListView libraryList; private EditText librarySearch; private String query=""; private int homePlace=0,homePeriod=0; private boolean folderView=false; private String homeFolder=null; private LinearLayout placeRow; private int[] placeCounts=null; private List<DocumentIndex.Item> indexed=new ArrayList<>(); private String indexedScope=null; private boolean indexReady=false; private volatile int indexEpoch=0;
    private final ExecutorService indexWorker=Executors.newSingleThreadExecutor(); private final Handler ui=new Handler(Looper.getMainLooper()); private Runnable scrollUpdate,findUpdate; private boolean restorePosition=true; private float lineSpacing=1.65f;
    private int paperTone=0;private boolean homeReverse=false;private volatile String pdfQuery="";private List<Integer> pdfHits=new ArrayList<>();private int pdfHitIdx=0;
    private boolean officeSingle=false,officeGrid=false,pdfGrid=false,editing=false,textEditing=false,officeThinHandled=false; private EditText editor; private File pendingSave; private String pendingName=""; private final android.util.LruCache<Integer,Bitmap> thumbs=new android.util.LruCache<Integer,Bitmap>(24*1024*1024){protected int sizeOf(Integer k,Bitmap b){return b.getByteCount();}};

    @Override protected void attachBaseContext(Context base){super.attachBaseContext(L.apply(base));}
    private void chooseLanguage(){
        String[] names={tr("시스템 설정 따르기"),"한국어","English"};
        dialog().setTitle(L.en?"Language":"언어 · Language").setSingleChoiceItems(names,L.choice,(d,w)->{d.dismiss();if(w==L.choice)return;getPreferences(0).edit().putInt("lang",w).commit();recreate();}).setNegativeButton(tr("취소"),null).show();
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        SharedPreferences p=getPreferences(0);
        dark=p.getBoolean("dark",false);keepOn=p.getBoolean("keepOn",false);restorePosition=p.getBoolean("restorePosition",true);homeReverse=p.getBoolean("homeReverse",false);loadView();
        home();accept(getIntent());
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);accept(intent);}
    private void accept(Intent i){Uri u=i.getData();if(Intent.ACTION_SEND.equals(i.getAction()))u=i.getParcelableExtra(Intent.EXTRA_STREAM);if(u!=null)open(u);}

    // ───────────────────────── 공통 UI 도구 ─────────────────────────
    private void palette(){
        if(dark){cBg=0xff000000;cCard=0xff1c1c1e;cLabel=0xffffffff;cSecondary=0xff98989f;cSeparator=0x66545458;cFill=0x3d767680;cAccent=0xff0a84ff;cBar=0xff161618;cDesk=0xff000000;cSheet=0xff1c1c1e;cSheetCard=0xff2c2c2e;cSegment=0xff636366;cRipple=0x33ffffff;}
        else{cBg=0xfff2f2f7;cCard=0xffffffff;cLabel=0xff000000;cSecondary=0xff6c6c70;cSeparator=0x333c3c43;cFill=0x1f767680;cAccent=0xff0064e0;cBar=0xfff9f9f9;cDesk=0xffe9e9ee;cSheet=0xfff2f2f7;cSheetCard=0xffffffff;cSegment=0xffffffff;cRipple=0x1f000000;}
    }
    private void applySystemBars(){
        Window w=getWindow();int color=viewerMode?cBar:cBg;w.setStatusBarColor(color);w.setNavigationBarColor(color);
        int flags=0;if(!dark)flags|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    private TextView text(String s,float size,int color,int weight){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(weight==1)t.setTypeface(MEDIUM);else if(weight==2)t.setTypeface(Typeface.DEFAULT_BOLD);return t;}
    private TextView label(String s,int size,int color){TextView t=text(s,size,color,0);t.setGravity(Gravity.CENTER_VERTICAL);return t;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w,h);}
    private LinearLayout.LayoutParams weight(int h){return new LinearLayout.LayoutParams(0,h,1);}
    private LinearLayout.LayoutParams sq(int size){return new LinearLayout.LayoutParams(dp(size),dp(size));}
    private GradientDrawable round(int color,float radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    private Drawable borderless(){return new RippleDrawable(ColorStateList.valueOf(cRipple),null,null);}
    private Drawable bounded(){return new RippleDrawable(ColorStateList.valueOf(cRipple),null,new ColorDrawable(Color.WHITE));}
    private Drawable pressable(GradientDrawable shape){Drawable.ConstantState cs=shape.getConstantState();Drawable mask=cs==null?new ColorDrawable(Color.WHITE):cs.newDrawable().mutate();return new RippleDrawable(ColorStateList.valueOf(cRipple),shape,mask);}
    private ImageButton icon(int res,String desc,int color,Runnable action){ImageButton b=new ImageButton(this);b.setImageResource(res);b.setImageTintList(ColorStateList.valueOf(color));b.setBackground(borderless());b.setScaleType(ImageView.ScaleType.CENTER);b.setContentDescription(desc);b.setTooltipText(desc);b.setOnClickListener(v->action.run());return b;}
    private TextView textButton(String s,int color,Runnable action){TextView t=text(s,16,color,0);t.setGravity(Gravity.CENTER);t.setPadding(dp(10),0,dp(10),0);t.setMinHeight(dp(48));t.setBackground(borderless());t.setOnClickListener(v->action.run());return t;}
    private TextView filledButton(String s,Runnable action){TextView t=text(s,16,0xffffffff,1);t.setGravity(Gravity.CENTER);t.setBackground(pressable(round(cAccent,12)));t.setOnClickListener(v->action.run());return t;}
    private void hairline(LinearLayout parent){View v=new View(this);v.setBackgroundColor(cSeparator);parent.addView(v,lp(-1,Math.max(1,dp(.5f))));}
    private AlertDialog.Builder dialog(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_DeviceDefault_Dialog_Alert:android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);}
    private void setStatus(String s){setStatus(s,true);}
    /** 아래 가운데 알림. stay=false면(쪽 번호) 잠깐 보였다가 사라져 문서를 가리지 않는다 */
    private void setStatus(String s,boolean stay){
        if(status==null)return;status.setText(s);if(!viewerMode)return;
        ui.removeCallbacks(hidePill);status.animate().cancel();boolean show=s!=null&&!s.isEmpty();
        status.setVisibility(show?View.VISIBLE:View.GONE);status.setAlpha(1f);if(show&&!stay)ui.postDelayed(hidePill,1800);
    }
    private final Runnable hidePill=()->{if(status!=null&&viewerMode)status.animate().alpha(0f).setDuration(260).withEndAction(()->{if(status!=null&&status.getAlpha()<.05f)status.setVisibility(View.GONE);}).start();};
    private void hideKeyboard(View v){if(v==null)return;InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.hideSoftInputFromWindow(v.getWindowToken(),0);}
    private int typeColor(String e){switch(e){case "pdf":return 0xffe5463b;case "doc":case "docx":return 0xff2f6bff;case "hwp":case "hwpx":return 0xff0a84a8;case "md":return 0xff8e5cd9;default:return 0xff8e8e93;}}
    private String shortType(String e){return e==null||e.isEmpty()?tr("문서"):e.toUpperCase(Locale.ROOT);}

    private interface IntPick{void pick(int i);}
    private interface BoolChange{void set(boolean b);}

    /** iOS 세그먼트 컨트롤 */
    private LinearLayout segmented(String[] labels,int selected,IntPick pick){
        LinearLayout s=row();s.setBackground(round(cFill,9));s.setPadding(dp(2),dp(2),dp(2),dp(2));
        TextView[] opts=new TextView[labels.length];
        for(int i=0;i<labels.length;i++){final int k=i;TextView t=text(labels[i],13,cLabel,0);t.setGravity(Gravity.CENTER);t.setSingleLine(true);opts[i]=t;s.addView(t,weight(-1));t.setOnClickListener(v->{paintSegments(opts,k);pick.pick(k);});}
        paintSegments(opts,selected);return s;
    }
    private void paintSegments(TextView[] opts,int k){for(int i=0;i<opts.length;i++){boolean on=i==k;opts[i].setBackground(on?round(cSegment,7):null);opts[i].setTypeface(on?MEDIUM:Typeface.DEFAULT);opts[i].setSelected(on);}}

    /** 아래에서 올라오는 시트 */
    private Dialog sheet(String heading,View body){
        Dialog d=new Dialog(this);d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box=column();float r=dp(14);GradientDrawable bg=new GradientDrawable();bg.setColor(cSheet);bg.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});box.setBackground(bg);box.setPadding(0,dp(6),0,dp(20));
        View grab=new View(this);grab.setBackground(round(dark?0xff48484a:0xffc7c7cc,3));LinearLayout.LayoutParams gp=lp(dp(36),dp(5));gp.gravity=Gravity.CENTER_HORIZONTAL;box.addView(grab,gp);
        LinearLayout head=row();head.setPadding(dp(20),0,dp(6),0);TextView h=text(heading,17,cLabel,2);h.setSingleLine(true);h.setEllipsize(TextUtils.TruncateAt.MIDDLE);head.addView(h,weight(-2));head.addView(textButton(tr("완료"),cAccent,d::dismiss));box.addView(head,lp(-1,dp(50)));
        ScrollView sc=new ScrollView(this);sc.addView(body,new FrameLayout.LayoutParams(-1,-2));box.addView(sc,lp(-1,-2));
        d.setContentView(box);d.setCanceledOnTouchOutside(true);d.show();
        Window w=d.getWindow();if(w!=null){w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.WRAP_CONTENT);w.setGravity(Gravity.BOTTOM);w.setDimAmount(.3f);w.setWindowAnimations(android.R.style.Animation_InputMethod);}
        return d;
    }
    private LinearLayout card(LinearLayout parent,String caption){
        if(caption!=null){TextView t=text(caption,13,cSecondary,0);t.setPadding(dp(32),dp(14),dp(20),dp(6));parent.addView(t,lp(-1,-2));}
        else parent.addView(new View(this),lp(-1,dp(6)));
        LinearLayout c=column();c.setBackground(round(cSheetCard,20));c.setClipToOutline(true);LinearLayout.LayoutParams p=lp(-1,-2);p.leftMargin=dp(16);p.rightMargin=dp(16);parent.addView(c,p);return c;
    }
    private void addRow(LinearLayout card,View v){if(card.getChildCount()>0){View s=new View(this);s.setBackgroundColor(cSeparator);LinearLayout.LayoutParams p=lp(-1,Math.max(1,dp(.5f)));p.leftMargin=dp(16);card.addView(s,p);}card.addView(v,lp(-1,-2));}
    private void actionRow(LinearLayout card,String label,int color,Runnable action){TextView t=text(label,17,color,0);t.setGravity(Gravity.CENTER_VERTICAL);t.setPadding(dp(16),0,dp(16),0);t.setMinHeight(dp(50));t.setBackground(bounded());t.setOnClickListener(v->action.run());addRow(card,t);}
    private void switchRow(LinearLayout card,String label,boolean value,BoolChange action){
        LinearLayout r=row();r.setPadding(dp(16),dp(6),dp(12),dp(6));r.setMinimumHeight(dp(50));
        r.addView(text(label,16,cLabel,0),weight(-2));
        Toggle tg=new Toggle(value);r.addView(tg,lp(dp(51),dp(31)));
        r.setBackground(bounded());r.setContentDescription(label);
        r.setOnClickListener(v->{tg.set(!tg.on,true);action.set(tg.on);});addRow(card,r);
    }
    private void segmentRow(LinearLayout card,String label,String[] options,int selected,IntPick pick){
        LinearLayout r=column();r.setPadding(dp(16),dp(12),dp(16),dp(12));r.addView(text(label,15,cLabel,0));
        LinearLayout.LayoutParams p=lp(-1,dp(34));p.topMargin=dp(8);r.addView(segmented(options,selected,pick),p);addRow(card,r);
    }
    private void menuSheet(String heading,List<String> labels,List<Runnable> actions,int destructive){
        LinearLayout body=column();LinearLayout c=card(body,null);Dialog[] ref=new Dialog[1];
        for(int i=0;i<labels.size();i++){final Runnable act=actions.get(i);actionRow(c,labels.get(i),i==destructive?RED:cAccent,()->{if(ref[0]!=null)ref[0].dismiss();act.run();});}
        ref[0]=sheet(heading,body);
    }
    /** iOS 스위치 */
    private final class Toggle extends FrameLayout{
        boolean on;final View knob;final GradientDrawable track;
        Toggle(boolean v){
            super(MainActivity.this);track=new GradientDrawable();track.setCornerRadius(dp(15.5f));setBackground(track);
            knob=new View(MainActivity.this);GradientDrawable k=new GradientDrawable();k.setShape(GradientDrawable.OVAL);k.setColor(0xffffffff);knob.setBackground(k);knob.setElevation(dp(2));
            addView(knob,new FrameLayout.LayoutParams(dp(27),dp(27),Gravity.CENTER_VERTICAL));setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);set(v,false);
        }
        void set(boolean v,boolean animate){on=v;track.setColor(on?SWITCH_ON:(dark?0xff39393d:0xffe9e9ea));float x=on?dp(22):dp(2);if(animate)knob.animate().translationX(x).setDuration(160).start();else knob.setTranslationX(x);}
    }

    private void disposeWeb(){officeReady=false;officeCount=0;if(scrollUpdate!=null)ui.removeCallbacks(scrollUpdate);if(findUpdate!=null)ui.removeCallbacks(findUpdate);if(web!=null){ViewParent parent=web.getParent();if(parent instanceof ViewGroup)((ViewGroup)parent).removeView(web);web.destroy();web=null;}}
    private void release(){savePage();pdfQuery="";pdfHits=new ArrayList<>();officeGrid=false;pdfGrid=false;editing=false;textEditing=false;editor=null;thumbs.evictAll();libraryList=null;librarySearch=null;pdfEpoch++;pdfList=null;full=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);generation++;busy=false;if(image!=null){image.setImageDrawable(null);image=null;}if(bitmap!=null){bitmap.recycle();bitmap=null;}PdfRenderer old=pdf;pdf=null;File oldFile=current;boolean oldTemporary=currentTemporary;current=null;currentTemporary=false;html="";worker.execute(()->closeOpenedDocument(old,oldFile,oldTemporary));}
    /** 원본은 절대 지우지 않고 앱이 만든 임시 파일만 정리한다 */
    private static void closeOpenedDocument(PdfRenderer renderer,File file,boolean temporary){try{if(renderer!=null)renderer.close();}catch(Exception ignored){}finally{if(temporary&&file!=null)file.delete();}}
    private boolean hasStorage(){return Build.VERSION.SDK_INT>=30?Environment.isExternalStorageManager():checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
    private void storage(){if(Build.VERSION.SDK_INT>=30){try{startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception ex){startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}}else requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE},STORAGE);}
    private void chooseFolder(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,FOLDER);}catch(Exception e){toast(tr("폴더 선택기를 열 수 없습니다."));}}

    // ───────────────────────── 홈 (문서 목록) ─────────────────────────
    private void home(){
        release();currentUri=null;loadView();disposeWeb();viewerMode=false;palette();prepareIndex();
        root=column();root.setBackgroundColor(cBg);setContentView(root);applySystemBars();
        bar=null;toolbar=null;controls=null;title=null;subtitle=null;

        LinearLayout head=column();head.setPadding(dp(16),dp(4),dp(6),dp(10));root.addView(head,lp(-1,-2));
        LinearLayout top=row();head.addView(top,lp(-1,dp(54)));
        // 2.0.1: 다른 청환 앱과 같은 윗줄 (작은 앱 아이콘 + 앱 이름 + 버튼)
        ImageView logo=new ImageView(this);logo.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams logoLp=lp(dp(30),dp(30));logoLp.rightMargin=dp(10);top.addView(logo,logoLp);
        TextView brand=text(tr("청환 문서 뷰어"),20,cLabel,2);brand.setSingleLine(true);brand.setEllipsize(android.text.TextUtils.TruncateAt.END);if(Build.VERSION.SDK_INT>=28)brand.setAccessibilityHeading(true);top.addView(brand,weight(-2));
        top.addView(icon(R.drawable.ic_folder,tr("폴더 선택"),cAccent,this::chooseFolder),sq(48));
        top.addView(icon(R.drawable.ic_more,tr("더보기"),cAccent,this::homeMenu),sq(48));
        top.addView(icon(R.drawable.ic_plus,tr("파일 열기"),cAccent,this::pick),sq(48));

        LinearLayout search=row();search.setBackground(round(cFill,10));search.setPadding(dp(8),0,dp(2),0);
        ImageView mag=new ImageView(this);mag.setImageResource(R.drawable.ic_search);mag.setImageTintList(ColorStateList.valueOf(cSecondary));search.addView(mag,sq(18));
        EditText field=new EditText(this);librarySearch=field;field.setBackground(null);field.setSingleLine(true);field.setTextSize(16);field.setHint(tr("이름·초성으로 찾기 (예: ㅎㅇㄹ)"));field.setTextColor(cLabel);field.setHintTextColor(cSecondary);field.setPadding(dp(6),0,dp(6),0);field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);field.setText(query);
        search.addView(field,weight(-1));
        ImageButton clear=icon(R.drawable.ic_close,tr("검색어 지우기"),cSecondary,()->field.setText(""));clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);search.addView(clear,sq(36));
        LinearLayout.LayoutParams slp=lp(-1,dp(38));slp.rightMargin=dp(10);head.addView(search,slp);

        LinearLayout seg=segmented(new String[]{tr("전체"),tr("최근"),tr("즐겨찾기")},homeTab,i->{if(i==homeTab)return;homeTab=i;homeSort=0;homeFolder=null;home();});
        LinearLayout.LayoutParams glp=lp(-1,dp(34));glp.topMargin=dp(10);glp.rightMargin=dp(10);head.addView(seg,glp);

        ListView list=new ListView(this);libraryList=list;list.setDivider(null);list.setDividerHeight(0);list.setSelector(new ColorDrawable(Color.TRANSPARENT));list.setCacheColorHint(Color.TRANSPARENT);list.setClipToPadding(false);list.setPadding(0,0,0,dp(28));
        root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout header=column();
        if(homeTab==0&&!hasStorage())header.addView(permissionCard());
        if(homeTab==0)addContinue(header);
        HorizontalScrollView chips=new HorizontalScrollView(this);chips.setHorizontalScrollBarEnabled(false);chipRow=row();chipRow.setPadding(dp(16),dp(14),dp(10),dp(2));chips.addView(chipRow);header.addView(chips,lp(-1,-2));paintChips();
        HorizontalScrollView places=new HorizontalScrollView(this);places.setHorizontalScrollBarEnabled(false);placeRow=row();placeRow.setPadding(dp(16),dp(8),dp(10),dp(2));places.addView(placeRow);header.addView(places,lp(-1,-2));placeCounts=null;paintPlaces();
        LinearLayout sec=row();sec.setPadding(dp(20),dp(12),dp(8),dp(4));
        if(homeFolder!=null){
            LinearLayout crumb=row();ImageView back=new ImageView(this);back.setImageResource(R.drawable.ic_back);back.setImageTintList(ColorStateList.valueOf(cAccent));crumb.addView(back,sq(20));
            TextView fn=text(Find.folderName(homeFolder,tr("내장 메모리"),tr("선택한 폴더")),20,cLabel,2);fn.setSingleLine(true);fn.setEllipsize(TextUtils.TruncateAt.MIDDLE);fn.setPadding(dp(4),0,0,0);crumb.addView(fn,weight(-2));
            crumb.setBackground(borderless());crumb.setContentDescription(tr("폴더 목록으로 돌아가기"));crumb.setOnClickListener(v->{homeFolder=null;home();});sec.addView(crumb,weight(-2));
        }else sec.addView(text(homeTab==0?(folderView?tr("폴더"):tr("모든 문서")):homeTab==1?tr("최근 열람"):tr("즐겨찾기"),20,cLabel,2),weight(-2));
        if(homeTab==0&&homeFolder==null){TextView fv=textButton(folderView?tr("문서별"):tr("폴더별"),cAccent,()->{folderView=!folderView;home();});fv.setTextSize(15);fv.setContentDescription(folderView?tr("문서 목록으로 보기"):tr("폴더별로 묶어 보기"));sec.addView(fv);}
        sortButton=textButton("",cAccent,this::chooseSort);sortButton.setTextSize(15);sec.addView(sortButton);
        header.addView(sec,lp(-1,-2));
        list.addHeaderView(header,null,false);
        status=text("",13,cSecondary,0);status.setGravity(Gravity.CENTER);status.setLineSpacing(0,1.25f);status.setPadding(dp(24),dp(16),dp(24),dp(8));list.addFooterView(status,null,false);

        field.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence a,int b,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();clear.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);showLibrary();}public void afterTextChanged(Editable e){}});
        field.setOnEditorActionListener((v,a,e)->{hideKeyboard(v);return true;});
        list.setOnItemClickListener((parent,v,p,id)->{Object o=parent.getItemAtPosition(p);if(o instanceof FolderEntry){homeFolder=((FolderEntry)o).path;home();return;}if(o instanceof DocumentIndex.Item){DocumentIndex.Item item=(DocumentIndex.Item)o;openKnown(item.uri,item.name,item.ext);}});
        list.setOnItemLongClickListener((parent,v,p,id)->{Object o=parent.getItemAtPosition(p);if(o instanceof DocumentIndex.Item)itemMenu((DocumentIndex.Item)o);return true;});
        list.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){if(state==SCROLL_STATE_TOUCH_SCROLL)hideKeyboard(field);}public void onScroll(AbsListView v,int a,int b,int c){}});
        showLibrary();
        if(!indexReady&&!scanning)refreshIndex();
    }
    private View permissionCard(){
        boolean folder=!getPreferences(0).getString("folder","").isEmpty();
        LinearLayout c=column();c.setBackground(round(cCard,14));c.setPadding(dp(16),dp(16),dp(16),dp(6));
        c.addView(text(folder?tr("선택한 폴더의 문서를 보여주고 있어요"):tr("기기 안의 문서를 한눈에 보려면"),17,cLabel,2));
        TextView body=text(folder?tr("기기 전체 문서를 보려면 파일 접근을 허용하세요."):tr("파일 접근을 허용하면 PDF·한글·워드·텍스트 문서를 자동으로 찾아 보여드려요. 원하지 않으면 특정 폴더만 고를 수도 있어요."),14,cSecondary,0);body.setLineSpacing(0,1.2f);
        LinearLayout.LayoutParams bp=lp(-1,-2);bp.topMargin=dp(6);c.addView(body,bp);
        LinearLayout.LayoutParams ap=lp(-1,dp(46));ap.topMargin=dp(14);c.addView(filledButton(tr("파일 접근 허용"),this::storage),ap);
        c.addView(textButton(folder?tr("다른 폴더 선택"):tr("폴더만 선택"),cAccent,this::chooseFolder),lp(-1,dp(46)));
        FrameLayout wrap=new FrameLayout(this);wrap.setPadding(dp(16),dp(6),dp(16),dp(4));wrap.addView(c,new FrameLayout.LayoutParams(-1,-2));return wrap;
    }
    private void addContinue(LinearLayout header){
        List<DocumentIndex.Item> rec=recentItems();if(rec.isEmpty())return;
        Map<String,Integer> pages=new HashMap<>();org.json.JSONArray a=recents();for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o!=null)pages.put(o.optString("uri"),o.optInt("pages",0));}
        LinearLayout sec=row();sec.setPadding(dp(20),dp(12),dp(8),dp(4));sec.addView(text(tr("이어서 보기"),20,cLabel,2),weight(-2));
        TextView more=textButton(tr("모두 보기"),cAccent,()->{homeTab=1;homeSort=0;home();});more.setTextSize(15);sec.addView(more);header.addView(sec,lp(-1,-2));
        HorizontalScrollView hs=new HorizontalScrollView(this);hs.setHorizontalScrollBarEnabled(false);LinearLayout strip=row();strip.setGravity(Gravity.TOP);strip.setPadding(dp(16),0,dp(4),0);hs.addView(strip);
        for(int i=0;i<Math.min(10,rec.size());i++){DocumentIndex.Item x=rec.get(i);Integer n=pages.get(x.uri.toString());LinearLayout.LayoutParams p=lp(dp(128),-2);p.rightMargin=dp(12);strip.addView(continueCard(x,n==null?0:n),p);}
        header.addView(hs,lp(-1,-2));
    }
    private View continueCard(DocumentIndex.Item x,int pages){
        LinearLayout c=column();
        FrameLayout thumb=new FrameLayout(this);thumb.setBackground(round(cCard,12));thumb.setClipToOutline(true);
        LinearLayout paper=column();GradientDrawable pg=round(dark?0xff2c2c2e:0xffffffff,3);pg.setStroke(Math.max(1,dp(.75f)),dark?0xff48484a:0x2e3c3c43);paper.setBackground(pg);paper.setPadding(dp(8),dp(9),dp(8),0);
        View t=new View(this);t.setBackgroundColor(dark?0xffe5e5ea:0xff1c1c1e);paper.addView(t,lp(dp(30),dp(4)));
        for(int k=0;k<3;k++){View l=new View(this);l.setBackgroundColor(dark?0xff48484a:0xffe1e1e6);LinearLayout.LayoutParams q=lp(k==2?dp(30):-1,dp(3));q.topMargin=dp(5);paper.addView(l,q);}
        View band=new View(this);band.setBackgroundColor((typeColor(x.ext)&0x00ffffff)|0x33000000);LinearLayout.LayoutParams bq=lp(-1,dp(16));bq.topMargin=dp(6);paper.addView(band,bq);
        thumb.addView(paper,new FrameLayout.LayoutParams(dp(64),dp(84),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        TextView badge=text(shortType(x.ext),9,0xffffffff,2);badge.setPadding(dp(5),dp(1),dp(5),dp(1));badge.setBackground(round(typeColor(x.ext),4));
        FrameLayout.LayoutParams bdp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);bdp.leftMargin=dp(8);bdp.topMargin=dp(8);thumb.addView(badge,bdp);
        c.addView(thumb,lp(-1,dp(104)));
        TextView n=text(x.name,13,cLabel,1);n.setSingleLine(true);n.setEllipsize(TextUtils.TruncateAt.END);LinearLayout.LayoutParams np=lp(-1,-2);np.topMargin=dp(7);c.addView(n,np);
        int saved=getPreferences(0).getInt("page:"+x.uri,-1);
        if(pages>0&&saved>=0){
            LinearLayout track=row();track.setBackground(round(cFill,2));track.setClipToOutline(true);
            int done=Math.min(pages,saved+1);View fill=new View(this);fill.setBackgroundColor(cAccent);track.addView(fill,new LinearLayout.LayoutParams(0,-1,done));track.addView(new View(this),new LinearLayout.LayoutParams(0,-1,Math.max(0,pages-done)));
            LinearLayout.LayoutParams pp=lp(-1,dp(3));pp.topMargin=dp(6);c.addView(track,pp);
        }
        String info=saved>0?trf("%s쪽부터",saved+1)+(pages>0?" · "+trf("총 %s쪽",pages):""):pages>0?trf("총 %s쪽",pages):tr("처음부터");
        TextView s=text(info,12,cSecondary,0);LinearLayout.LayoutParams ip=lp(-1,-2);ip.topMargin=dp(3);c.addView(s,ip);
        c.setBackground(new RippleDrawable(ColorStateList.valueOf(cRipple),null,round(Color.WHITE,12)));c.setContentDescription(x.name+", "+info);
        c.setOnClickListener(v->openKnown(x.uri,x.name,x.ext));c.setOnLongClickListener(v->{itemMenu(x);return true;});
        return c;
    }
    private int[] typeCounts=null;
    private void paintChips(){
        if(chipRow==null)return;chipRow.removeAllViews();
        for(int i=0;i<DocumentIndex.TYPES.length;i++){final int k=i;boolean on=i==homeType;if(typeCounts!=null&&i>0&&typeCounts[i]==0&&!on)continue;String label=tr(DocumentIndex.TYPES[i])+(typeCounts==null?"":" "+typeCounts[i]);TextView c=text(label,14,on?(dark?0xff000000:0xffffffff):cLabel,1);c.setGravity(Gravity.CENTER);c.setPadding(dp(14),0,dp(14),0);c.setBackground(pressable(round(on?cLabel:cCard,17)));c.setSelected(on);c.setOnClickListener(v->{homeType=k;paintChips();showLibrary();});LinearLayout.LayoutParams p=lp(-2,dp(34));p.rightMargin=dp(8);chipRow.addView(c,p);}
    }
    private static final String[] PLACES={"모든 위치","다운로드","카카오톡","문서 폴더","선택한 폴더","기타"};
    private static final String[] PERIODS={"모든 기간","오늘","이번 주","이번 달","올해"};
    private TextView chip(String label,boolean on,Runnable r){TextView c=text(label,14,on?(dark?0xff000000:0xffffffff):cLabel,1);c.setGravity(Gravity.CENTER);c.setPadding(dp(14),0,dp(14),0);c.setBackground(pressable(round(on?cLabel:cCard,17)));c.setSelected(on);c.setOnClickListener(v->r.run());return c;}
    /** 기간 · 위치 칩 */
    private void paintPlaces(){
        if(placeRow==null)return;placeRow.removeAllViews();
        TextView period=chip((homePeriod==0?tr("기간"):tr(PERIODS[homePeriod]))+" ▾",homePeriod!=0,()->dialog().setTitle(tr("수정한 기간")).setSingleChoiceItems(trAll(PERIODS),homePeriod,(d,w)->{homePeriod=w;d.dismiss();placeCounts=null;showLibrary();paintPlaces();}).setNegativeButton(tr("취소"),null).show());
        period.setContentDescription(tr("기간으로 거르기")+": "+tr(PERIODS[homePeriod]));LinearLayout.LayoutParams pp=lp(-2,dp(34));pp.rightMargin=dp(8);placeRow.addView(period,pp);
        View bar=new View(this);bar.setBackgroundColor(cSeparator);LinearLayout.LayoutParams bp=lp(Math.max(1,dp(1)),dp(20));bp.rightMargin=dp(8);bp.gravity=Gravity.CENTER_VERTICAL;placeRow.addView(bar,bp);
        for(int i=0;i<PLACES.length;i++){final int k=i;boolean on=i==homePlace;if(placeCounts!=null&&i>0&&placeCounts[i]==0&&!on)continue;if(i==Find.OTHER&&placeCounts!=null&&placeCounts[i]==placeCounts[0]&&!on)continue;
            TextView c=chip(tr(PLACES[i])+(placeCounts==null||i==0?"":" "+placeCounts[i]),on,()->{homePlace=k;homeFolder=null;paintPlaces();showLibrary();});LinearLayout.LayoutParams p=lp(-2,dp(34));p.rightMargin=dp(8);placeRow.addView(c,p);}
    }
    static final class FolderEntry{final String path;int count;long time;FolderEntry(String p){path=p;}}
    private void showFolders(List<DocumentIndex.Item> items){
        LinkedHashMap<String,FolderEntry> map=new LinkedHashMap<>();
        for(DocumentIndex.Item x:items){String w=x.where==null?"":x.where;FolderEntry f=map.get(w);if(f==null){f=new FolderEntry(w);map.put(w,f);}f.count++;f.time=Math.max(f.time,x.time);}
        List<FolderEntry> fs=new ArrayList<>(map.values());
        Comparator<FolderEntry> cmp=homeSort==1?Comparator.comparing((FolderEntry f)->Find.folderName(f.path,tr("내장 메모리"),tr("선택한 폴더")),String.CASE_INSENSITIVE_ORDER):homeSort==3?Comparator.comparingInt((FolderEntry f)->f.count).reversed():Comparator.comparingLong((FolderEntry f)->f.time).reversed();
        if(homeReverse)cmp=cmp.reversed();fs.sort(cmp);
        libraryList.setAdapter(new BaseAdapter(){
            public int getCount(){return fs.size();}public Object getItem(int p){return fs.get(p);}public long getItemId(int p){return p;}
            public View getView(int p,View recycled,ViewGroup parent){FolderRow r=recycled instanceof FolderRow?(FolderRow)recycled:new FolderRow();r.bind(fs.get(p),p==0,p==fs.size()-1);return r;}
        });
        if(sortButton!=null){sortButton.setText(sortLabels()[Math.max(0,Math.min(homeSort,3))]+(descending()?" ↓":" ↑"));}
        setStatus((fs.isEmpty()?tr("찾은 문서가 없어요"):trf("%s개 폴더",fs.size())+" · "+trf("%s개 문서",items.size()))+"\n"+trf("청환 문서 뷰어 %s · made by 청환",VERSION));
    }
    private final class FolderRow extends FrameLayout{
        final LinearLayout cell;final TextView nameView,sub,count;final View sep;
        FolderRow(){
            super(MainActivity.this);setPadding(dp(16),0,dp(16),0);
            cell=column();addView(cell,new FrameLayout.LayoutParams(-1,-2));
            LinearLayout line=row();line.setPadding(dp(14),dp(10),dp(12),dp(10));line.setMinimumHeight(dp(58));cell.addView(line,lp(-1,-2));
            ImageView ic=new ImageView(MainActivity.this);ic.setImageResource(R.drawable.ic_folder);ic.setImageTintList(ColorStateList.valueOf(cAccent));line.addView(ic,sq(26));
            LinearLayout col=column();col.setPadding(dp(14),0,dp(8),0);line.addView(col,weight(-2));
            nameView=text("",16,cLabel,0);nameView.setSingleLine(true);nameView.setEllipsize(TextUtils.TruncateAt.END);col.addView(nameView);
            sub=text("",13,cSecondary,0);sub.setSingleLine(true);sub.setEllipsize(TextUtils.TruncateAt.START);col.addView(sub);
            count=text("",15,cSecondary,0);line.addView(count);
            ImageView chev=new ImageView(MainActivity.this);chev.setImageResource(R.drawable.ic_chevron_right);chev.setImageTintList(ColorStateList.valueOf(dark?0xff5a5a5f:0xffc4c4c7));LinearLayout.LayoutParams cp=sq(13);cp.leftMargin=dp(8);line.addView(chev,cp);
            sep=new View(MainActivity.this);sep.setBackgroundColor(cSeparator);LinearLayout.LayoutParams sl=lp(-1,Math.max(1,dp(.5f)));sl.leftMargin=dp(54);cell.addView(sep,sl);
        }
        void bind(FolderEntry f,boolean first,boolean last){
            float r=dp(12),t=first?r:0,b=last?r:0;GradientDrawable g=new GradientDrawable();g.setColor(cCard);g.setCornerRadii(new float[]{t,t,t,t,b,b,b,b});cell.setBackground(pressable(g));
            sep.setVisibility(last?View.GONE:View.VISIBLE);String name=Find.folderName(f.path,tr("내장 메모리"),tr("선택한 폴더")),path=Find.folderPath(f.path,tr("내장 메모리"),tr("선택한 폴더"));
            nameView.setText(name.isEmpty()?tr("알 수 없는 위치"):name);sub.setText(path);count.setText(String.valueOf(f.count));setContentDescription(name+", "+trf("%s개 문서",f.count));
        }
    }
    private String[] sortLabels(){return new String[]{homeTab==0?tr("수정일 순"):homeTab==1?tr("열어본 순"):tr("추가한 순"),tr("이름 순"),tr("형식 순"),tr("크기 순")};}
    private void chooseSort(){dialog().setTitle(tr("정렬")).setSingleChoiceItems(sortLabels(),homeSort,(d,w)->{homeSort=w;d.dismiss();showLibrary();}).setNeutralButton(descending()?tr("오름차순으로"):tr("내림차순으로"),(d,w)->{homeReverse=!homeReverse;getPreferences(0).edit().putBoolean("homeReverse",homeReverse).apply();showLibrary();}).setNegativeButton(tr("취소"),null).show();}
    /** 지금 정렬이 큰 값(최신·큰 파일·ㅎ→ㄱ)부터인지 */
    private boolean descending(){boolean def=homeSort==0||homeSort==3;return def!=homeReverse;}
    private void homeMenu(){
        ArrayList<String> l=new ArrayList<>();ArrayList<Runnable> a=new ArrayList<>();
        l.add(tr("기본 보기 설정"));a.add(this::settings);
        l.add(L.en?"Language":"언어 · Language");a.add(this::chooseLanguage);
        l.add(dark?tr("라이트 모드로 보기"):tr("다크 모드로 보기"));a.add(()->{dark=!dark;getPreferences(0).edit().putBoolean("dark",dark).apply();home();});
        l.add(tr("폴더 선택"));a.add(this::chooseFolder);
        if(!hasStorage()){l.add(tr("기기 전체 파일 접근 허용"));a.add(this::storage);}
        l.add(tr("문서 다시 찾기"));a.add(()->{homeTab=0;invalidateIndex();home();});
        long kept=dirSize(new File(getFilesDir(),"recent-documents"))+dirSize(new File(getFilesDir(),"edit-backup"));
        if(kept>0){l.add(trf("보관한 복사본 지우기 (%s)",android.text.format.Formatter.formatShortFileSize(this,kept)));a.add(this::clearCopies);}
        l.add(tr("앱 정보"));a.add(this::about);
        int d=l.size();l.add(tr("최근 기록 모두 지우기"));a.add(this::clearRecent);
        menuSheet(tr("문서"),l,a,d);
    }
    private void itemMenu(DocumentIndex.Item x){
        ArrayList<String> l=new ArrayList<>();ArrayList<Runnable> a=new ArrayList<>();
        l.add(tr("열기"));a.add(()->openKnown(x.uri,x.name,x.ext));
        l.add(tr("다른 앱으로 열기"));a.add(()->shareItem(x,false));
        l.add(tr("공유"));a.add(()->shareItem(x,true));
        l.add(isFavorite(x.uri)?tr("즐겨찾기에서 빼기"):tr("즐겨찾기에 추가"));a.add(()->toggleFavorite(x.uri,x.name,x.ext,x.bytes));
        l.add(tr("파일 정보"));a.add(()->info(x.name,x.ext,x.bytes,x.time,x.where));
        int d=-1;if(homeTab==1&&libraryList!=null){d=l.size();l.add(tr("최근 기록에서 지우기"));a.add(()->removeRecent(x.uri));}
        menuSheet(x.name,l,a,d);
    }
    private void info(String n,String e,long bytes,long time,String where){
        String w=when(time);
        dialog().setTitle(n).setMessage(tr("형식")+"  "+shortType(e)+"\n"+tr("크기")+"  "+(bytes>0?android.text.format.Formatter.formatFileSize(this,bytes):tr("알 수 없음"))+(w.isEmpty()?"":"\n"+tr("날짜")+"  "+w)+(where==null||where.isEmpty()?"":"\n"+tr("위치")+"  "+where)).setPositiveButton(tr("확인"),null).show();
    }
    private static long dirSize(File d){File[] fs=d.listFiles();long n=0;if(fs!=null)for(File f:fs)n+=f.isFile()?f.length():0;return n;}
    private void clearCopies(){dialog().setTitle(tr("보관한 복사본을 지울까요?")).setMessage(tr("최근 문서를 원본 없이도 열 수 있게 앱 안에 보관한 사본과, 고쳐 저장하기 전 원본 백업을 지워요. 원본 파일과 열람 기록은 그대로예요.")).setNegativeButton(tr("취소"),null).setPositiveButton(tr("지우기"),(d,w)->{worker.execute(()->{DocumentIndex.clear(this);File[] fs=new File(getFilesDir(),"edit-backup").listFiles();if(fs!=null)for(File f:fs)f.delete();runOnUiThread(()->{toast(tr("지웠어요."));home();});});}).show();}
    private void about(){dialog().setTitle(tr("청환 문서 뷰어")).setMessage(tr("버전")+" "+VERSION+"\n\n"+tr("광고·계정·인터넷 권한 없이 기기 안에서만 동작해요.\nPDF · 한글(HWP/HWPX) · 워드(DOC/DOCX) · 마크다운 · 텍스트 문서를 열 수 있어요.")).setPositiveButton(tr("확인"),null).show();}
    private void clearRecent(){dialog().setTitle(tr("최근 기록을 모두 지울까요?")).setMessage(tr("열람 기록과 앱에 보관한 복사본을 지워요. 원본 파일은 그대로 남아요.")).setNegativeButton(tr("취소"),null).setPositiveButton(tr("지우기"),(d,w)->{SharedPreferences.Editor ed=getPreferences(0).edit().remove("recent");for(String k:getPreferences(0).getAll().keySet())if(k.startsWith("page:"))ed.remove(k);ed.apply();worker.execute(()->DocumentIndex.clear(this));home();}).show();}
    private void removeRecent(Uri u){org.json.JSONArray a=recents(),out=new org.json.JSONArray();for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o!=null&&!u.toString().equals(o.optString("uri")))out.put(o);}getPreferences(0).edit().putString("recent",out.toString()).remove("page:"+u).apply();File b=DocumentIndex.backup(this,u);worker.execute(b::delete);if(libraryList!=null)home();}
    private String indexScope(){return hasStorage()+"|"+getPreferences(0).getString("folder","");}
    /** 빈 목록도 정상 캐시로 취급한다. 범위가 바뀔 때만 디스크에서 읽는다 */
    private void prepareIndex(){String scope=indexScope();if(scope.equals(indexedScope))return;indexEpoch++;scanning=false;indexedScope=scope;DocumentIndex.Snapshot cached=DocumentIndex.loadIndex(this,scope);indexReady=cached!=null;indexed=indexReady?cached.items:new ArrayList<>();}
    /** 명시적인 다시 찾기·폴더 변경·권한 변경: 같은 범위라면 기존 목록은 유지 */
    private void invalidateIndex(){String scope=indexScope();if(!scope.equals(indexedScope))indexed=new ArrayList<>();indexedScope=scope;indexEpoch++;indexReady=false;scanning=false;}
    private void refreshIndex(){
        if(libraryList==null||scanning||indexReady)return;
        final String folder=getPreferences(0).getString("folder","");final boolean granted=hasStorage();final String scope=granted+"|"+folder;final int epoch=++indexEpoch;
        if(!scope.equals(indexedScope)){indexedScope=scope;indexed=new ArrayList<>();}scanning=true;showLibrary();
        indexWorker.execute(()->{try{List<DocumentIndex.Item> result=dedupe(DocumentIndex.scan(this,folder.isEmpty()?null:Uri.parse(folder),granted));
            if(epoch!=indexEpoch)return;DocumentIndex.saveIndex(this,scope,new DocumentIndex.Snapshot(result,System.currentTimeMillis()));
            runOnUiThread(()->{if(destroyed||epoch!=indexEpoch||!scope.equals(indexedScope))return;scanning=false;if(!scope.equals(indexScope())){if(libraryList!=null){invalidateIndex();home();}return;}indexed=result;indexReady=true;if(libraryList!=null)showLibrary();});
        }catch(Exception e){runOnUiThread(()->{if(destroyed||epoch!=indexEpoch)return;scanning=false;if(libraryList!=null){showLibrary();toast(tr("문서를 다시 찾지 못했어요."));}});}});
    }
    /** 같은 파일이 전체 접근과 폴더 선택 양쪽에서 두 번 잡히지 않게: 이름·크기·수정 시각이 같으면 하나만 */
    private static List<DocumentIndex.Item> dedupe(List<DocumentIndex.Item> in){LinkedHashMap<String,DocumentIndex.Item> m=new LinkedHashMap<>();for(DocumentIndex.Item x:in)m.putIfAbsent(x.name.toLowerCase(Locale.ROOT)+"|"+x.bytes+"|"+(x.time/2000),x);return new ArrayList<>(m.values());}
    private List<DocumentIndex.Item> recentItems(){ArrayList<DocumentIndex.Item> out=new ArrayList<>();org.json.JSONArray a=recents();for(int i=0;i<a.length();i++)try{org.json.JSONObject o=a.getJSONObject(i);String n=o.getString("name");Uri u=Uri.parse(o.getString("uri"));String e=o.optString("ext",DocumentIndex.ext(n));File backup=DocumentIndex.backup(this,u);out.add(new DocumentIndex.Item(u,n,e,backup.isFile()?tr("최근 열람 · 복사본 보관"):tr("최근 열람"),o.optLong("time",a.length()-i),o.optLong("size",0)));}catch(Exception ignored){}return out;}
    private void showLibrary(){
        if(libraryList==null)return;
        List<DocumentIndex.Item> all=new ArrayList<>(homeTab==1?recentItems():homeTab==2?favoriteItems():indexed);
        String q=query.trim();String type=DocumentIndex.TYPES[Math.max(0,Math.min(homeType,DocumentIndex.TYPES.length-1))];
        all.removeIf(x->!q.isEmpty()&&!Find.matches(x.name,q)&&!(x.where!=null&&Find.matches(Find.folderPath(x.where,tr("내장 메모리"),tr("선택한 폴더")),q)));
        long now=System.currentTimeMillis();all.removeIf(x->!Find.inPeriod(x.time,homePeriod,now));
        int[] pc=new int[6];pc[0]=all.size();for(DocumentIndex.Item x:all)pc[Find.place(x.where)]++;
        boolean placesChanged=placeCounts==null||!Arrays.equals(placeCounts,pc);placeCounts=pc;if(placesChanged)paintPlaces();
        all.removeIf(x->homePlace!=0&&Find.place(x.where)!=homePlace);
        if(homeFolder!=null)all.removeIf(x->!homeFolder.equals(x.where));
        int[] counts=new int[DocumentIndex.TYPES.length];counts[0]=all.size();for(DocumentIndex.Item x:all){int t=Arrays.asList(DocumentIndex.TYPES).indexOf(DocumentIndex.type(x.ext));if(t>0)counts[t]++;}
        boolean changed=typeCounts==null||!Arrays.equals(typeCounts,counts);typeCounts=counts;if(changed)paintChips();
        all.removeIf(x->homeType!=0&&!DocumentIndex.type(x.ext).equals(type));
        Comparator<DocumentIndex.Item> cmp=homeSort==1?Comparator.comparing(x->x.name,String.CASE_INSENSITIVE_ORDER):homeSort==2?Comparator.comparing((DocumentIndex.Item x)->DocumentIndex.type(x.ext)).thenComparing(x->x.name,String.CASE_INSENSITIVE_ORDER):homeSort==3?Comparator.comparingLong((DocumentIndex.Item x)->x.bytes).reversed():Comparator.comparingLong((DocumentIndex.Item x)->x.time).reversed();
        if(homeReverse)cmp=cmp.reversed();all.sort(cmp);
        if(folderView&&homeFolder==null&&homeTab==0){showFolders(all);return;}
        libraryList.setAdapter(new LibraryAdapter(all,favoriteSet()));
        if(sortButton!=null){sortButton.setText(sortLabels()[Math.max(0,Math.min(homeSort,3))]+(descending()?" ↓":" ↑"));sortButton.setContentDescription(tr("정렬")+": "+sortLabels()[Math.max(0,Math.min(homeSort,3))]+(descending()?tr(", 내림차순"):tr(", 오름차순")));}
        String msg;
        if(!all.isEmpty())msg=trf("%s개 문서",all.size());
        else if(!q.isEmpty())msg=trf("‘%s’ 이름의 문서가 없어요",query.trim());
        else if(homePeriod!=0||homePlace!=0)msg=tr("조건에 맞는 문서가 없어요");
        else if(homeTab==0)msg=scanning?"":tr("찾은 문서가 없어요. 오른쪽 위 ＋ 버튼으로 파일을 열 수 있어요");
        else if(homeTab==1)msg=tr("아직 열어본 문서가 없어요");
        else msg=tr("문서를 길게 누르면 즐겨찾기에 추가할 수 있어요");
        if(scanning&&homeTab==0)msg=msg.isEmpty()?tr("문서를 찾는 중…"):msg+tr(" · 문서를 찾는 중…");
        setStatus(msg+"\n"+trf("청환 문서 뷰어 %s · made by 청환",VERSION));
    }
    /** 검색어와 맞는 부분을 강조 */
    private CharSequence highlight(String s){
        String q=query.trim();if(q.isEmpty()||s==null)return s;int[] m=Find.match(s,q);if(m==null)return s;
        android.text.SpannableString sp=new android.text.SpannableString(s);sp.setSpan(new android.text.style.ForegroundColorSpan(cAccent),m[0],m[1],0);sp.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),m[0],m[1],0);return sp;
    }
    private String meta(DocumentIndex.Item x){
        StringBuilder b=new StringBuilder();if(x.bytes>0)b.append(android.text.format.Formatter.formatShortFileSize(this,x.bytes));
        String d=when(x.time);if(!d.isEmpty()){if(b.length()>0)b.append(" · ");b.append(d);}
        String w=x.where==null?"":Find.folderName(x.where,tr("내장 메모리"),tr("선택한 폴더"));
        if(!w.isEmpty()){if(b.length()>0)b.append(" · ");b.append(w);}return b.toString();
    }
    private String when(long t){
        if(t<100000000000L)return "";Calendar now=Calendar.getInstance(),c=Calendar.getInstance();c.setTimeInMillis(t);Date date=new Date(t);
        boolean sameYear=now.get(Calendar.YEAR)==c.get(Calendar.YEAR);int diff=now.get(Calendar.DAY_OF_YEAR)-c.get(Calendar.DAY_OF_YEAR);
        if(sameYear&&diff==0)return tr("오늘")+" "+new java.text.SimpleDateFormat("HH:mm",Locale.KOREA).format(date);
        if(sameYear&&diff==1)return tr("어제");
        if(sameYear)return new java.text.SimpleDateFormat(L.en?"MMM d":"M월 d일",L.en?Locale.ENGLISH:Locale.KOREA).format(date);
        return new java.text.SimpleDateFormat("yyyy.M.d",Locale.KOREA).format(date);
    }
    private final class LibraryAdapter extends BaseAdapter{
        final List<DocumentIndex.Item> items;final Set<String> favs;
        LibraryAdapter(List<DocumentIndex.Item> i,Set<String> f){items=i;favs=f;}
        public int getCount(){return items.size();}
        public Object getItem(int p){return items.get(p);}
        public long getItemId(int p){return p;}
        public View getView(int p,View recycled,ViewGroup parent){LibRow r=recycled instanceof LibRow?(LibRow)recycled:new LibRow();DocumentIndex.Item x=items.get(p);r.bind(x,p==0,p==items.size()-1,favs.contains(x.uri.toString()));return r;}
    }
    /** 둥근 카드 안에 묶인 목록 한 줄 */
    private final class LibRow extends FrameLayout{
        final LinearLayout cell;final TextView tag,nameView,sub;final ImageView star;final View sep;
        LibRow(){
            super(MainActivity.this);setPadding(dp(16),0,dp(16),0);
            cell=column();cell.setDuplicateParentStateEnabled(true);addView(cell,new FrameLayout.LayoutParams(-1,-2));
            LinearLayout line=row();line.setPadding(dp(14),dp(10),dp(12),dp(10));line.setMinimumHeight(dp(62));cell.addView(line,lp(-1,-2));
            FrameLayout doc=new FrameLayout(MainActivity.this);GradientDrawable g=round(dark?0xff2c2c2e:0xffffffff,4);g.setStroke(Math.max(1,dp(.75f)),dark?0xff48484a:0x2e3c3c43);doc.setBackground(g);doc.setClipToOutline(true);
            View l1=new View(MainActivity.this);l1.setBackgroundColor(dark?0xff48484a:0xffd1d1d6);FrameLayout.LayoutParams a=new FrameLayout.LayoutParams(-1,dp(2));a.leftMargin=dp(5);a.rightMargin=dp(5);a.topMargin=dp(7);doc.addView(l1,a);
            View l2=new View(MainActivity.this);l2.setBackgroundColor(dark?0xff48484a:0xffd1d1d6);FrameLayout.LayoutParams b=new FrameLayout.LayoutParams(-1,dp(2));b.leftMargin=dp(5);b.rightMargin=dp(10);b.topMargin=dp(12);doc.addView(l2,b);
            tag=text("",7.5f,0xffffffff,2);tag.setGravity(Gravity.CENTER);tag.setIncludeFontPadding(false);doc.addView(tag,new FrameLayout.LayoutParams(-1,dp(14),Gravity.BOTTOM));
            line.addView(doc,lp(dp(30),dp(38)));
            LinearLayout col=column();col.setPadding(dp(12),0,dp(8),0);line.addView(col,weight(-2));
            nameView=text("",16,cLabel,0);nameView.setMaxLines(2);nameView.setEllipsize(TextUtils.TruncateAt.END);col.addView(nameView);
            sub=text("",13,cSecondary,0);sub.setSingleLine(true);sub.setEllipsize(TextUtils.TruncateAt.MIDDLE);LinearLayout.LayoutParams sp=lp(-1,-2);sp.topMargin=dp(1);col.addView(sub,sp);
            star=new ImageView(MainActivity.this);star.setImageResource(R.drawable.ic_star);star.setImageTintList(ColorStateList.valueOf(0xffffb800));star.setContentDescription(tr("즐겨찾기"));line.addView(star,sq(15));
            ImageView chev=new ImageView(MainActivity.this);chev.setImageResource(R.drawable.ic_chevron_right);chev.setImageTintList(ColorStateList.valueOf(dark?0xff5a5a5f:0xffc4c4c7));LinearLayout.LayoutParams cp=sq(13);cp.leftMargin=dp(8);line.addView(chev,cp);
            sep=new View(MainActivity.this);sep.setBackgroundColor(cSeparator);LinearLayout.LayoutParams sl=lp(-1,Math.max(1,dp(.5f)));sl.leftMargin=dp(56);cell.addView(sep,sl);
        }
        void bind(DocumentIndex.Item x,boolean first,boolean last,boolean fav){
            float r=dp(12),t=first?r:0,b=last?r:0;GradientDrawable g=new GradientDrawable();g.setColor(cCard);g.setCornerRadii(new float[]{t,t,t,t,b,b,b,b});cell.setBackground(pressable(g));
            sep.setVisibility(last?View.GONE:View.VISIBLE);nameView.setText(highlight(x.name));sub.setText(highlight(meta(x)));star.setVisibility(fav?View.VISIBLE:View.GONE);
            tag.setText(shortType(x.ext));tag.setBackgroundColor(typeColor(x.ext));setContentDescription(x.name+", "+meta(x));
        }
    }

    // ───────────────────────── 즐겨찾기 ─────────────────────────
    private org.json.JSONArray favorites(){try{return new org.json.JSONArray(getPreferences(0).getString("favorites","[]"));}catch(Exception x){return new org.json.JSONArray();}}
    private Set<String> favoriteSet(){HashSet<String> s=new HashSet<>();org.json.JSONArray a=favorites();for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o!=null)s.add(o.optString("uri"));}return s;}
    private boolean isFavorite(Uri u){return u!=null&&favoriteSet().contains(u.toString());}
    private void toggleFavorite(Uri u,String n,String e,long size){
        org.json.JSONArray a=favorites();org.json.JSONArray out=new org.json.JSONArray();boolean removed=false;
        try{
            for(int i=0;i<a.length();i++){org.json.JSONObject o=a.getJSONObject(i);if(u.toString().equals(o.optString("uri")))removed=true;else out.put(o);}
            if(!removed){org.json.JSONArray withNew=new org.json.JSONArray();withNew.put(new org.json.JSONObject().put("uri",u.toString()).put("name",n).put("ext",e).put("time",System.currentTimeMillis()).put("size",size));for(int i=0;i<out.length();i++)withNew.put(out.get(i));out=withNew;}
            getPreferences(0).edit().putString("favorites",out.toString()).apply();toast(removed?tr("즐겨찾기에서 뺐어요."):tr("즐겨찾기에 추가했어요."));
        }catch(Exception ignored){}
        if(libraryList!=null)showLibrary();
    }
    private List<DocumentIndex.Item> favoriteItems(){ArrayList<DocumentIndex.Item> out=new ArrayList<>();org.json.JSONArray a=favorites();for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o==null)continue;try{String n=o.getString("name");out.add(new DocumentIndex.Item(Uri.parse(o.getString("uri")),n,o.optString("ext",DocumentIndex.ext(n)),tr("즐겨찾기"),o.optLong("time",0),o.optLong("size",0)));}catch(Exception ignored){}}return out;}

    // ───────────────────────── 파일 열기 ─────────────────────────
    private void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,PICK);}catch(Exception e){toast(tr("파일 선택기를 열 수 없습니다."));}}
    @Override protected void onActivityResult(int r,int result,Intent d){super.onActivityResult(r,result,d);if(r==FOLDER&&result==RESULT_OK&&d!=null&&d.getData()!=null){try{takeAccess(d);getPreferences(0).edit().putString("folder",d.getData().toString()).apply();homeTab=0;invalidateIndex();home();}catch(Exception e){toast(tr("폴더 접근 권한을 저장하지 못했습니다."));}return;}if(r==PICK&&result==RESULT_OK&&d!=null&&d.getData()!=null){takeAccess(d);open(d.getData());}if(r==SAVE_AS){File tmp=pendingSave;pendingSave=null;if(result==RESULT_OK&&d!=null&&d.getData()!=null&&tmp!=null){takeAccess(d);finishSave(tmp,d.getData(),pendingName);}else if(tmp!=null)tmp.delete();}}
    private void takeAccess(Intent d){int f=d.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);try{getContentResolver().takePersistableUriPermission(d.getData(),f);}catch(Exception e){try{getContentResolver().takePersistableUriPermission(d.getData(),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}}}
    private String filename(Uri u){if("file".equals(u.getScheme()))return new File(u.getPath()).getName();try(Cursor c=getContentResolver().query(u,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst()&&c.getString(0)!=null)return c.getString(0);}catch(Exception ignored){}String s=u.getLastPathSegment();return s==null?tr("문서"):s;}
    private String format(String n,Uri u){String e=DocumentIndex.ext(n);if(Arrays.asList("pdf","doc","docx","hwp","hwpx","md","markdown","txt").contains(e))return e;String mime=null;try{mime=getContentResolver().getType(u);}catch(Exception ignored){}if(mime==null)return "";mime=mime.toLowerCase(Locale.ROOT);if(mime.contains("hwpx")||mime.contains("hwp+zip"))return "hwpx";if(mime.contains("hwp"))return "hwp";if(mime.equals("application/pdf"))return "pdf";if(mime.equals("application/msword"))return "doc";if(mime.contains("wordprocessingml"))return "docx";if(mime.equals("text/markdown")||mime.equals("text/x-markdown"))return "md";if(mime.equals("text/plain"))return "txt";return "";}
    private void open(Uri u){openKnown(u,filename(u),"");}
    private InputStream openSource(Uri u)throws IOException{try{if("file".equals(u.getScheme()))return new FileInputStream(new File(u.getPath()));InputStream in=getContentResolver().openInputStream(u);if(in==null)throw new IOException(tr("파일 접근 불가"));return in;}catch(Exception ex){File saved=DocumentIndex.backup(this,u);if(saved.isFile()){runOnUiThread(()->toast(tr("원본 접근 권한이 없어 보관된 복사본을 엽니다.")));return new FileInputStream(saved);}throw new IOException(tr("원본 파일에 접근할 수 없습니다. 파일 열기에서 다시 선택해 주세요."),ex);}}
    private String detect(File f,String hinted)throws IOException{byte[] sig=new byte[8];int n;try(InputStream in=new FileInputStream(f)){n=in.read(sig);}if(n>=4&&sig[0]=='%'&&sig[1]=='P'&&sig[2]=='D'&&sig[3]=='F')return "pdf";if(n>=4&&sig[0]=='P'&&sig[1]=='K'){try(java.util.zip.ZipFile z=new java.util.zip.ZipFile(f)){if(z.getEntry("word/document.xml")!=null)return "docx";if(z.getEntry("Contents/header.xml")!=null)return "hwpx";}catch(Exception ignored){}}
        if(n>=8&&(sig[0]&255)==0xd0&&(sig[1]&255)==0xcf){if(hinted.equals("hwp")||hinted.equals("doc"))return hinted;try(org.apache.poi.poifs.filesystem.POIFSFileSystem fs=new org.apache.poi.poifs.filesystem.POIFSFileSystem(f,true)){if(fs.getRoot().hasEntry("FileHeader"))return "hwp";if(fs.getRoot().hasEntry("WordDocument"))return "doc";}catch(Exception ignored){}}
        if(hinted.equals("markdown"))return "md";return hinted;}
    private void openKnown(Uri u,String n,String known){openKnown(u,n,known,null);}
    private void openKnown(Uri u,String n,String known,String password){
        if(!"content".equals(u.getScheme())&&!"file".equals(u.getScheme())){toast(tr("지원하지 않는 파일 위치입니다."));return;}
        hideKeyboard(librarySearch);String hinted=known.isEmpty()?format(n,u):known;release();currentUri=u;name=n;ext=hinted;page=0;officePage=1;zoom=1;officeThinHandled=false;loadView();
        viewerBase(n);subtitle.setText(hinted.isEmpty()?"":shortType(hinted));setStatus(tr("문서 여는 중…"));
        ProgressBar progress=new ProgressBar(this);content.addView(progress,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER));final int g=generation;
        worker.execute(()->{File f=null;PdfRenderer p=null;boolean temporary=false;try{if(g!=generation)return;
            // 기기 안 파일은 원본을 읽고, content URI만 임시 파일로 스트림 복사한다.
            if("file".equals(u.getScheme())){String path=u.getPath();if(path==null)throw new IOException(tr("원본 파일에 접근할 수 없습니다. 파일 열기에서 다시 선택해 주세요."));f=new File(path);if(!f.isFile()||!f.canRead())throw new IOException(tr("원본 파일에 접근할 수 없습니다. 파일 열기에서 다시 선택해 주세요."));}
            else{f=File.createTempFile("doc-",".bin",getCacheDir());temporary=true;try(InputStream in=openSource(u);OutputStream out=new FileOutputStream(f)){byte[] buf=new byte[32768];for(int k;(k=in.read(buf))!=-1;){if(g!=generation)throw new InterruptedIOException();out.write(buf,0,k);}}}
            if(g!=generation)throw new InterruptedIOException();
            String e=detect(f,hinted);if(e.isEmpty())throw new IOException(tr("PDF, DOC, DOCX, HWP, HWPX, MD, TXT를 지원합니다."));String body="";int count=0;if(e.equals("pdf")){p=openPdf(f,password);count=p.getPageCount();if(count==0)throw new IOException(tr("빈 PDF입니다."));}else body=OfficeReader.read(f,e);
            if(g!=generation)throw new InterruptedIOException();DocumentIndex.store(this,u,f);final File ready=f;final boolean readyTemporary=temporary;final PdfRenderer renderer=p;final String result=body,fmt=e;final int pages=count;
            runOnUiThread(()->{if(destroyed||g!=generation){closeOpenedDocument(renderer,ready,readyTemporary);return;}current=ready;currentTemporary=readyTemporary;pdf=renderer;pageCount=pages;html=result;ext=fmt;try{remember(u,n,fmt,ready.length(),pages);if(keepOn)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(renderer!=null){page=restorePosition?Math.max(0,Math.min(pageCount-1,getPreferences(0).getInt(pageKey(),0))):0;showPdf();if(page>0)toast(trf("%s쪽부터 이어서 볼게요.",page+1));}else{officePage=restorePosition?getPreferences(0).getInt(pageKey(),0)+1:1;showOffice();if(officePage>1)toast(trf("%s쪽부터 이어서 볼게요.",officePage));}}catch(OutOfMemoryError x){showOpenError(x);}});
        }catch(Exception|LinkageError|OutOfMemoryError x){closeOpenedDocument(p,f,temporary);if(g!=generation)return;runOnUiThread(()->{if(g==generation&&!destroyed){if(x instanceof com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException){askPdfPassword(u,n,known,password!=null);return;}showOpenError(x);}});}});
    }
    private void showOpenError(Throwable x){home();dialog().setTitle(tr("문서를 열 수 없어요")).setMessage(x.getMessage()==null?x.getClass().getSimpleName():x.getMessage()).setPositiveButton(tr("다른 파일 선택"),(d,w)->pick()).setNegativeButton(tr("닫기"),null).show();}
    private PdfRenderer nativePdf(File file)throws IOException{
        ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
        try{return new PdfRenderer(fd);}catch(IOException|RuntimeException|Error ex){try{fd.close();}catch(IOException ignored){}throw ex;}
    }
    /** 암호가 걸린 PDF는 비밀번호로 풀어 앱 안의 임시 파일로 만든 뒤 연다(안드로이드 8~15 공통) */
    private PdfRenderer openPdf(File source,String password)throws IOException{
        if(password==null)try{return nativePdf(source);}catch(SecurityException|IOException encrypted){/* 암호가 있을 수 있으니 아래에서 풀어 본다 */}
        File plain=File.createTempFile("pdf-unlocked-",".pdf",getCacheDir());
        try(com.tom_roush.pdfbox.pdmodel.PDDocument doc=com.tom_roush.pdfbox.pdmodel.PDDocument.load(source,password==null?"":password,com.tom_roush.pdfbox.io.MemoryUsageSetting.setupMixed(16L*1024*1024).setTempDir(getCacheDir()))){
            doc.setAllSecurityToBeRemoved(true);doc.save(plain);
            return nativePdf(plain);
        }finally{plain.delete();}
    }
    /** PDF 비밀번호 입력. 비밀번호는 저장하지 않고 이 문서를 여는 데만 쓴다 */
    private void askPdfPassword(Uri u,String n,String known,boolean wrong){
        setStatus(tr("암호로 보호된 PDF"));
        final EditText input=new EditText(this);input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setHint(tr("PDF 비밀번호"));input.setTextColor(cLabel);input.setHintTextColor(cSecondary);
        LinearLayout box=column();box.setPadding(dp(24),dp(8),dp(24),0);box.addView(input);
        final int g=generation;
        AlertDialog dialog=dialog().setTitle(tr("PDF 비밀번호 입력")).setMessage(wrong?tr("비밀번호가 올바르지 않습니다. 다시 입력하세요."):tr("이 PDF를 열려면 비밀번호가 필요합니다. 비밀번호는 저장하지 않습니다."))
            .setView(box).setPositiveButton(tr("열기"),(a,b)->{if(g==generation)openKnown(u,n,known,input.getText().toString());})
            .setNegativeButton(tr("취소"),(a,b)->{if(g==generation)home();}).setOnCancelListener(a->{if(g==generation)home();}).create();
        input.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_DONE){dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();return true;}return false;});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if(dialog.getWindow()!=null){dialog.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,WindowManager.LayoutParams.FLAG_SECURE);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);}
        input.requestFocus();dialog.show();
    }
    private void remember(Uri u,String n,String e,long size,int pages){org.json.JSONArray a=recents();org.json.JSONArray out=new org.json.JSONArray();try{int known=pages;for(int i=0;i<a.length();i++){org.json.JSONObject o=a.getJSONObject(i);if(known<=0&&u.toString().equals(o.optString("uri")))known=o.optInt("pages",0);}out.put(new org.json.JSONObject().put("uri",u.toString()).put("name",n).put("ext",e).put("time",System.currentTimeMillis()).put("size",size).put("pages",known));for(int i=0;i<a.length()&&out.length()<50;i++){org.json.JSONObject o=a.getJSONObject(i);if(!u.toString().equals(o.getString("uri")))out.put(o);}getPreferences(0).edit().putString("recent",out.toString()).apply();}catch(Exception ignored){}}
    private void setRecentPages(Uri u,int pages){if(u==null||pages<=0)return;org.json.JSONArray a=recents();boolean changed=false;try{for(int i=0;i<a.length();i++){org.json.JSONObject o=a.getJSONObject(i);if(u.toString().equals(o.optString("uri"))&&o.optInt("pages",0)!=pages){o.put("pages",pages);changed=true;}}if(changed)getPreferences(0).edit().putString("recent",a.toString()).apply();}catch(Exception ignored){}}
    private org.json.JSONArray recents(){try{return new org.json.JSONArray(getPreferences(0).getString("recent","[]"));}catch(Exception x){return new org.json.JSONArray();}}

    // ───────────────────────── 뷰어 화면 틀 ─────────────────────────
    private void viewerBase(String n){
        disposeWeb();viewerMode=true;palette();
        root=column();root.setBackgroundColor(cDesk);setContentView(root);applySystemBars();
        libraryList=null;librarySearch=null;chipRow=null;sortButton=null;
        bar=column();bar.setBackgroundColor(cBar);root.addView(bar,lp(-1,-2));
        FrameLayout top=new FrameLayout(this);bar.addView(top,lp(-1,dp(52)));hairline(bar);
        LinearLayout back=row();back.setPadding(dp(4),0,dp(10),0);ImageView chev=new ImageView(this);chev.setImageResource(R.drawable.ic_back);chev.setImageTintList(ColorStateList.valueOf(cAccent));back.addView(chev,sq(24));back.addView(text(tr("문서"),17,cAccent,0));
        back.setBackground(borderless());back.setContentDescription(tr("문서 목록으로 돌아가기"));back.setOnClickListener(v->home());top.addView(back,new FrameLayout.LayoutParams(-2,-1,Gravity.START|Gravity.CENTER_VERTICAL));
        LinearLayout center=column();center.setGravity(Gravity.CENTER);
        title=text(n.replaceFirst("(?i)\\.(pdf|hwpx?|docx?|md|markdown|txt)$",""),15,cLabel,2);title.setSingleLine(true);title.setEllipsize(TextUtils.TruncateAt.MIDDLE);title.setGravity(Gravity.CENTER);center.addView(title,lp(-1,-2));
        subtitle=text("",11,cSecondary,0);subtitle.setSingleLine(true);subtitle.setGravity(Gravity.CENTER);center.addView(subtitle,lp(-1,-2));
        FrameLayout.LayoutParams cp=new FrameLayout.LayoutParams(-1,-1);cp.leftMargin=dp(100);cp.rightMargin=dp(100);top.addView(center,cp);
        LinearLayout right=row();right.setPadding(0,0,dp(4),0);TextView aa=text("Aa",18,cAccent,1);aa.setGravity(Gravity.CENTER);aa.setBackground(borderless());aa.setContentDescription(tr("보기 설정"));aa.setTooltipText(tr("보기 설정"));aa.setOnClickListener(v->settings());right.addView(aa,sq(48));right.addView(icon(R.drawable.ic_more,tr("더보기"),cAccent,this::viewerMenu),sq(48));
        top.addView(right,new FrameLayout.LayoutParams(-2,-1,Gravity.END|Gravity.CENTER_VERTICAL));
        FrameLayout stage=new FrameLayout(this);root.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        content=new FrameLayout(this);stage.addView(content,new FrameLayout.LayoutParams(-1,-1));
        status=text("",13,0xffffffff,1);status.setGravity(Gravity.CENTER);status.setPadding(dp(12),0,dp(12),0);status.setBackground(round(0xc01c1c1e,14));status.setVisibility(View.GONE);status.setContentDescription(tr("쪽 번호. 눌러서 쪽 이동"));status.setOnClickListener(v->{if(pdf!=null)jump();else if(web!=null&&!editing)officeJump();});
        FrameLayout.LayoutParams pp=new FrameLayout.LayoutParams(-2,dp(28),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);pp.bottomMargin=dp(14);stage.addView(status,pp);
        toolbar=column();toolbar.setBackgroundColor(cBar);hairline(toolbar);controls=row();controls.setGravity(Gravity.CENTER);controls.setPadding(dp(6),0,dp(6),0);toolbar.addView(controls,lp(-1,dp(58)));root.addView(toolbar,lp(-1,-2));
    }
    /** 아이콘 아래에 짧은 이름을 붙인 도구 버튼 */
    private void tool(int res,String label,String desc,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);b.setBackground(borderless());b.setContentDescription(desc);b.setTooltipText(desc);b.setOnClickListener(v->action.run());
        ImageView i=new ImageView(this);i.setImageResource(res);i.setImageTintList(ColorStateList.valueOf(cAccent));b.addView(i,sq(24));
        TextView t=text(label,10.5f,cAccent,1);t.setSingleLine(true);LinearLayout.LayoutParams tp=lp(-2,-2);tp.topMargin=dp(2);b.addView(t,tp);
        controls.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
    }
    private void glyphTool(String s,float size,String label,String desc,Runnable action){
        LinearLayout b=column();b.setGravity(Gravity.CENTER);b.setBackground(borderless());b.setContentDescription(desc);b.setTooltipText(desc);b.setOnClickListener(v->action.run());
        TextView g=text(s,size,cAccent,1);g.setGravity(Gravity.CENTER);g.setIncludeFontPadding(false);b.addView(g,lp(-2,dp(24)));
        TextView t=text(label,10.5f,cAccent,1);LinearLayout.LayoutParams tp=lp(-2,-2);tp.topMargin=dp(2);b.addView(t,tp);
        controls.addView(b,new LinearLayout.LayoutParams(0,dp(54),1));
    }
    private void viewerMenu(){
        ArrayList<String> l=new ArrayList<>();ArrayList<Runnable> a=new ArrayList<>();
        l.add(tr("보기 설정"));a.add(this::settings);
        if(canEditFormat(ext)&&!editing&&!textEditing){l.add(tr("편집"));a.add(this::startEdit);}
        if(pdf!=null||officeCount>0){l.add(tr("쪽 이동"));a.add(()->{if(pdf!=null)jump();else officeJump();});}
        if(pdf!=null){l.add(continuous?tr("한 쪽씩 넘겨 보기"):tr("세로 스크롤로 보기"));a.add(this::togglePdfMode);}
        l.add(full?tr("도구 모음 표시"):tr("전체 화면으로 보기"));a.add(this::toggleFull);
        if(web!=null){l.add(tr("PDF로 저장"));a.add(this::printPdf);}
        if(current!=null){l.add(tr("공유"));a.add(this::shareCurrent);}
        if(currentUri!=null){Uri u=currentUri;String n=name,e=ext;long size=current==null?0:current.length();l.add(isFavorite(u)?tr("즐겨찾기에서 빼기"):tr("즐겨찾기에 추가"));a.add(()->toggleFavorite(u,n,e,size));}
        l.add(tr("다른 파일 열기"));a.add(this::pick);
        String where=currentUri!=null&&"file".equals(currentUri.getScheme())?new File(currentUri.getPath()).getParent():tr("공유받은 파일 · 파일 선택기");
        long size=current==null?0:current.length();String n=name,e=ext;
        l.add(tr("문서 정보"));a.add(()->info(n,e,size,0,where));
        menuSheet(name,l,a,-1);
    }

    // ───────────────────────── 한글 · 워드 · 텍스트 ─────────────────────────
    private boolean pagedOffice(){return officePaged&&Arrays.asList("hwp","hwpx","doc","docx").contains(ext);}
    private void officeStatus(){if(web==null)return;if(subtitle!=null)subtitle.setText(shortType(ext)+(pagedOffice()?" · "+tr("쪽 보기")+" · "+(officeSingle?tr("한 쪽씩"):tr("세로 스크롤")):" · "+tr("읽기 보기")+" · "+tr("세로 스크롤")+" · "+textZoom+"%")+(officeCount>0?" · "+trf("%s쪽",officeCount):""));if(editing){setStatus("");return;}if(officeCount>0)setStatus(officePage+" / "+officeCount,false);else setStatus(pagedOffice()?tr("쪽 나누는 중…"):"");}
    private void officeControls(){
        if(controls==null)return;controls.removeAllViews();editing=false;
        if(officeGrid){closeBar(tr("모아보기 · 쪽을 누르면 그 쪽으로 가요"),this::closeOfficeGrid);return;}
        if(pagedOffice()){
            tool(R.drawable.ic_pages,tr("모아보기"),tr("쪽 모아보기"),this::openOfficeGrid);
            modeTool(officeSingle,this::toggleOfficeSingle);
            tool(R.drawable.ic_search,tr("검색"),tr("본문 검색"),this::search);
            tool(R.drawable.ic_edit,tr("편집"),tr("편집"),this::startEdit);
            tool(R.drawable.ic_bookmark,tr("목차"),tr("목차와 책갈피"),this::marksSheet);
        }else{
            tool(R.drawable.ic_search,tr("검색"),tr("본문 검색"),this::search);
            tool(R.drawable.ic_edit,tr("편집"),tr("편집"),this::startEdit);
            glyphTool(L.en?"A":"가",13,tr("작게"),tr("글자 작게"),()->changeText(-10));glyphTool(L.en?"A":"가",19,tr("크게"),tr("글자 크게"),()->changeText(10));
            tool(R.drawable.ic_bookmark,tr("목차"),tr("목차"),this::marksSheet);
        }
        officeStatus();
    }
    /** 아래 도구 모음 자리에 안내 문구와 닫기 버튼만 둔다 */
    private void closeBar(String hint,Runnable close){
        TextView t=text(hint,13,cSecondary,0);t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);t.setPadding(dp(12),0,dp(8),0);controls.addView(t,weight(-2));
        controls.addView(textButton(tr("닫기"),cAccent,close));
    }
    /** 보기 방식 버튼: 누르면 바뀔 방식을 아이콘과 이름으로 보여 준다 */
    private void modeTool(boolean single,Runnable toggle){String now=single?tr("한 쪽씩"):tr("세로 스크롤"),next=single?tr("세로 스크롤"):tr("한 쪽씩");tool(single?R.drawable.ic_mode_scroll:R.drawable.ic_mode_page,single?tr("→ 스크롤"):tr("→ 한 쪽씩"),trf("지금: %s · 누르면 %s",now,next),toggle);}
    private void toggleOfficeSingle(){officeSingle=!officeSingle;putView("officeSingle",officeSingle);if(web!=null)web.evaluateJavascript("viewerMode('"+(officeSingle?"single":"scroll")+"');viewerGo("+(officePage-1)+")",null);officeControls();toast(officeSingle?tr("한 쪽씩 보기: 옆으로 밀거나 화면 양쪽 끝을 눌러 넘겨요."):tr("세로 스크롤로 보기"));}
    private void openOfficeGrid(){if(web==null||officeCount<=0)return;officeGrid=true;web.evaluateJavascript("viewerMode('grid');viewerGo("+(officePage-1)+")",null);officeControls();}
    private void closeOfficeGrid(){officeGrid=false;if(web!=null)web.evaluateJavascript("viewerMode('"+(officeSingle?"single":"scroll")+"');viewerGo("+(officePage-1)+")",null);officeControls();}
    private void chooseOfficePage(int n){if(web==null)return;officeGrid=false;officePage=Math.max(1,Math.min(Math.max(1,officeCount),n+1));web.evaluateJavascript("viewerMode('"+(officeSingle?"single":"scroll")+"');viewerGo("+(officePage-1)+")",null);officeControls();savePage();}
    private void changeText(int amount){textZoom=Math.max(60,Math.min(250,textZoom+amount));putView("textZoom",textZoom);reflowOffice();}
    private void reflowOffice(){if(web==null)return;if(!officeReady){showOffice();return;}WebView w=web;int target=officePage-1;officeReady=false;w.evaluateJavascript("viewerRebuild("+pagedOffice()+","+(pagedOffice()?1.0:textZoom/100.0)+","+lineSpacing+","+(!tableFit)+","+officeFit+")",v->{if(w!=web)return;officeReady=true;readOfficeCount(w,target);});officeStatus();}
    private void readOfficeCount(WebView w,int target){w.evaluateJavascript("JSON.stringify({n:viewerCount,limit:viewerLimit,thin:viewerThin})",v->{if(w!=web)return;try{String decoded=new org.json.JSONArray("["+v+"]").getString(0);org.json.JSONObject o=new org.json.JSONObject(decoded);officeCount=o.optInt("n");if(o.optBoolean("limit"))toast(tr("500쪽을 넘는 문서는 읽기 보기로 전환합니다."));if(o.optBoolean("thin")&&officeCount>=4&&pagedOffice()&&!officeThinHandled){officeThinHandled=true;if(!getPreferences(0).contains(viewKey("officePaged"))){officePaged=false;showOffice();toast(tr("쪽 나눔이 어긋나 읽기 보기로 보여 드려요."));return;}}if(officeCount>0){officePage=Math.min(officeCount,Math.max(1,target+1));w.evaluateJavascript((officeSingle&&pagedOffice()?"viewerMode('single');":"")+"viewerGo("+(officePage-1)+")",null);setRecentPages(currentUri,officeCount);}officeStatus();}catch(Exception e){officeCount=0;officeStatus();}});}
    private void officeJump(){if(officeCount<=0){toast(tr("A4 페이지 보기에서 쓸 수 있어요. 보기 설정에서 켜 주세요."));return;}EditText field=new EditText(this);field.setInputType(2);field.setText(String.valueOf(officePage));field.selectAll();FrameLayout box=new FrameLayout(this);box.setPadding(dp(20),dp(4),dp(20),0);box.addView(field);dialog().setTitle(tr("쪽 이동")+" · "+trf("총 %s쪽",officeCount)).setView(box).setPositiveButton(tr("이동"),(d,w)->{try{int p=Integer.parseInt(field.getText().toString());if(p<1||p>officeCount)throw new Exception();officePage=p;if(web!=null)web.evaluateJavascript("viewerGo("+(p-1)+")",null);officeStatus();}catch(Exception e){toast(tr("쪽 번호를 확인하세요."));}}).setNegativeButton(tr("취소"),null).show();}
    private void printPdf(){if(web==null||!officeReady){toast(tr("문서를 준비 중입니다."));return;}dialog().setTitle(tr("PDF로 저장")).setMessage(tr("다음 화면에서 프린터를 ‘PDF로 저장’으로 고른 뒤 저장 버튼을 누르세요. 지금 보이는 글자 크기와 쪽 나눔이 그대로 들어가고, 원본 파일은 바뀌지 않아요.")).setNegativeButton(tr("취소"),null).setPositiveButton(tr("계속"),(d,w)->{try{android.print.PrintManager pm=(android.print.PrintManager)getSystemService(PRINT_SERVICE);android.print.PrintAttributes attr=new android.print.PrintAttributes.Builder().setMediaSize(android.print.PrintAttributes.MediaSize.ISO_A4).setMinMargins(android.print.PrintAttributes.Margins.NO_MARGINS).setColorMode(android.print.PrintAttributes.COLOR_MODE_COLOR).build();String filename=name.replaceFirst("(?i)\\.(docx?|hwpx?|md|txt)(?:\\s.*)?$","");pm.print(filename,web.createPrintDocumentAdapter(filename),attr);}catch(Exception ex){toast(tr("PDF 저장 화면을 열 수 없습니다."));}}).show();}
    private void showOffice(){int target=officePage-1;disposeWeb();content.removeAllViews();web=new WebView(this);WebView w=web;WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);s.setBuiltInZoomControls(true);s.setDisplayZoomControls(false);s.setSupportZoom(true);s.setUseWideViewPort(true);s.setLoadWithOverviewMode(true);s.setTextZoom(100);s.setDefaultTextEncodingName("UTF-8");w.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){pageLink(r.getUrl()==null?"":r.getUrl().toString());return true;}
            @Override public boolean shouldOverrideUrlLoading(WebView v,String url){pageLink(url);return true;}
            @Override public void onPageFinished(WebView v,String url){if(v==web){officeReady=true;readOfficeCount(v,target);}}});
        GestureDetector swipe=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){if(!officeSingle||officeGrid||editing||!pagedOffice()||officeCount<=0||a==null||b==null)return false;float dx=b.getX()-a.getX();if(Math.abs(dx)<dp(60)||Math.abs(vx)<Math.abs(vy)*1.3f)return false;int next=Math.max(1,Math.min(officeCount,officePage+(dx<0?1:-1)));if(next!=officePage){officePage=next;w.evaluateJavascript("viewerGo("+(officePage-1)+")",null);officeStatus();savePage();}return true;}});
        GestureDetector taps=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){public boolean onSingleTapConfirmed(MotionEvent e){if(editing||officeGrid||w!=web)return false;
                if(officeSingle&&pagedOffice()&&officeCount>0&&w.getWidth()>0){float x=e.getX()/w.getWidth();int next=x<.22f?officePage-1:x>.78f?officePage+1:officePage;if(next!=officePage){next=Math.max(1,Math.min(officeCount,next));if(next!=officePage){officePage=next;w.evaluateJavascript("viewerGo("+(officePage-1)+")",null);officeStatus();savePage();}return true;}}
                toggleFull();return true;}});
        w.setOnTouchListener((v,e)->{swipe.onTouchEvent(e);taps.onTouchEvent(e);return false;});w.setBackgroundColor(deskColor());content.addView(w,new FrameLayout.LayoutParams(-1,-1));w.setOnScrollChangeListener((v,x,y,ox,oy)->{if(officeCount<=0||w!=web)return;if(scrollUpdate!=null)ui.removeCallbacks(scrollUpdate);scrollUpdate=()->{if(w!=web)return;w.evaluateJavascript("viewerCurrent()",r->{if(w!=web)return;try{officePage=Math.max(1,Integer.parseInt(r));officeStatus();savePage();}catch(Exception ignored){}});};ui.postDelayed(scrollUpdate,180);});w.loadDataWithBaseURL(DocPages.BASE,DocPages.html(html,pagedOffice()?100:textZoom,lineSpacing,paperTone==0&&dark?3:paperTone,pagedOffice(),tableFit,officeSingle,officeFit),"text/html","UTF-8",null);officeControls();}
    private void pageLink(String url){if(url!=null&&url.startsWith("viewer://page/"))try{int n=Integer.parseInt(url.substring(14));ui.post(()->chooseOfficePage(n));}catch(Exception ignored){}}
    /** 본문 검색: 아래 도구 모음이 검색창으로 바뀜 */
    private void search(){
        if(web==null||controls==null)return;WebView w=web;controls.removeAllViews();
        LinearLayout box=row();box.setBackground(round(cFill,10));box.setPadding(dp(8),0,dp(4),0);
        ImageView mag=new ImageView(this);mag.setImageResource(R.drawable.ic_search);mag.setImageTintList(ColorStateList.valueOf(cSecondary));box.addView(mag,sq(16));
        EditText f=new EditText(this);f.setBackground(null);f.setSingleLine(true);f.setTextSize(16);f.setHint(tr("본문에서 찾기"));f.setTextColor(cLabel);f.setHintTextColor(cSecondary);f.setPadding(dp(6),0,dp(4),0);f.setImeOptions(EditorInfo.IME_ACTION_SEARCH);box.addView(f,weight(-1));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(36),1);bp.leftMargin=dp(8);controls.addView(box,bp);
        controls.addView(icon(R.drawable.ic_up,tr("이전 결과"),cAccent,()->{if(web!=null)web.findNext(false);}),sq(44));
        controls.addView(icon(R.drawable.ic_down,tr("다음 결과"),cAccent,()->{if(web!=null)web.findNext(true);}),sq(44));
        controls.addView(textButton(tr("완료"),cAccent,()->{hideKeyboard(f);if(findUpdate!=null)ui.removeCallbacks(findUpdate);if(web!=null){web.setFindListener(null);web.clearMatches();}officeControls();}));
        w.setFindListener((active,total,done)->{if(done&&w==web)setStatus(total==0?tr("찾는 내용이 없어요"):trf("%s / %s개 찾음",active+1,total));});
        f.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence a,int b,int c,int d){}public void onTextChanged(CharSequence s,int a,int b,int c){if(findUpdate!=null)ui.removeCallbacks(findUpdate);String q=s.toString();findUpdate=()->{if(w!=web)return;if(q.isEmpty()){w.clearMatches();officeStatus();}else w.findAllAsync(q);};ui.postDelayed(findUpdate,250);}public void afterTextChanged(Editable e){}});
        f.setOnEditorActionListener((v,a,e)->{hideKeyboard(v);if(web!=null)web.findNext(true);return true;});
        f.requestFocus();f.post(()->{InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.showSoftInput(f,InputMethodManager.SHOW_IMPLICIT);});
    }
    private String pageKey(){return "page:"+(currentUri==null?"":currentUri.toString());}
    private void savePage(){if(currentUri!=null&&restorePosition&&(pdf!=null||officeCount>0)){SharedPreferences.Editor ed=getPreferences(0).edit().putInt(pageKey(),pdf!=null?page:Math.max(0,officePage-1));if(pdf!=null&&continuous&&pdfList!=null&&pdfList.getChildCount()>0)ed.putInt("off:"+currentUri,pdfList.getChildAt(0).getTop());ed.apply();}}

    // ───────────────────────── 편집 · 저장 ─────────────────────────
    private boolean canEditFormat(String e){return Arrays.asList("hwp","hwpx","docx","txt","md").contains(e);}
    private void startEdit(){
        if(pdf!=null){toast(tr("PDF는 글자를 고칠 수 없어요."));return;}
        if(ext.equals("doc")){dialog().setTitle(tr("이 형식은 고칠 수 없어요")).setMessage(tr("옛 워드(DOC) 문서는 보기만 할 수 있어요. 워드에서 DOCX로 저장하면 이 앱에서 고칠 수 있어요.")).setPositiveButton(tr("확인"),null).show();return;}
        if(ext.equals("txt")||ext.equals("md")){textEditor();return;}
        if(web==null||!officeReady){toast(tr("문서를 준비 중입니다."));return;}
        WebView w=web;w.evaluateJavascript("window.viewerEditable===true",v->{
            if(w!=web)return;
            if(!"true".equals(v)){dialog().setTitle(tr("고칠 수 있는 문단이 없어요")).setMessage(ext.equals("hwp")?tr("배포용 문서이거나, 모든 문단에 표·그림 같은 개체가 섞여 있어요."):tr("모든 문단에 표·그림 같은 개체가 섞여 있어요.")).setPositiveButton(tr("확인"),null).show();return;}
            if(officeGrid){officeGrid=false;}
            w.evaluateJavascript("viewerEdit(true)",null);editing=true;editControls();
            dialog().setTitle(tr("편집")).setMessage(tr("점선으로 둘린 문단을 눌러 글자를 고친 뒤 ‘저장’을 누르세요.\n\n· 표 안의 글자도 고칠 수 있어요.\n· 표·그림이 들어 있는 문단, 문단 번호는 고칠 수 없어요.\n· 고친 문단 안에서는 앞뒤 글자 모양을 최대한 유지해요.")).setPositiveButton(tr("확인"),null).show();
        });
    }
    private void editControls(){
        if(controls==null)return;controls.removeAllViews();setStatus("");
        controls.addView(textButton(tr("취소"),cAccent,this::cancelEdit));
        TextView t=text(tr("편집 중"),13,cSecondary,0);t.setGravity(Gravity.CENTER);controls.addView(t,weight(-2));
        TextView save=filledButton(tr("저장"),this::saveEdits);save.setPadding(dp(18),0,dp(18),0);LinearLayout.LayoutParams lp=lp(-2,dp(36));lp.rightMargin=dp(6);controls.addView(save,lp);
        if(subtitle!=null)subtitle.setText(shortType(ext)+tr(" · 편집 중"));
    }
    private void cancelEdit(){
        if(textEditing){String now=editor==null?"":editor.getText().toString();String was=editor==null?"":String.valueOf(editor.getTag());if(now.equals(was)){textEditing=false;showOffice();return;}
            dialog().setTitle(tr("고친 내용을 버릴까요?")).setNegativeButton(tr("계속 편집"),null).setPositiveButton(tr("버리기"),(d,x)->{textEditing=false;showOffice();}).show();return;}
        if(web==null){editing=false;return;}WebView w=web;
        w.evaluateJavascript("viewerEdits()",v->{if(w!=web)return;String json=decodeJs(v);
            if(json.equals("{}")||json.isEmpty()){w.evaluateJavascript("viewerEdit(false)",null);editing=false;officeControls();return;}
            dialog().setTitle(tr("고친 내용을 버릴까요?")).setNegativeButton(tr("계속 편집"),null).setPositiveButton(tr("버리기"),(d,x)->{editing=false;showOffice();}).show();});
    }
    private static String decodeJs(String v){try{return new org.json.JSONArray("["+v+"]").getString(0);}catch(Exception e){return "";}}
    private void saveEdits(){
        if(textEditing){String text=editor==null?"":editor.getText().toString();final File src=current;chooseSave(out->OfficeReader.writeText(text,OfficeReader.charsetOf(src),out));return;}
        if(web==null)return;WebView w=web;
        w.evaluateJavascript("viewerEdits()",v->{if(w!=web)return;String json=decodeJs(v);Map<String,String> edits=new LinkedHashMap<>();
            try{org.json.JSONObject o=new org.json.JSONObject(json);Iterator<String> it=o.keys();while(it.hasNext()){String k=it.next();edits.put(k,o.getString(k));}}catch(Exception e){toast(tr("고친 내용을 읽지 못했어요."));return;}
            if(edits.isEmpty()){w.evaluateJavascript("viewerEdit(false)",null);editing=false;officeControls();toast(tr("바뀐 글자가 없어요."));return;}
            final String e=ext;final File src=current;
            chooseSave(out->{if(e.equals("hwp"))HwpEdit.apply(src,edits,out);else XmlDoc.edit(src,e.equals("docx"),edits,out);});
        });
    }
    private interface SaveWriter{void write(OutputStream out)throws Exception;}
    /** 저장 위치 고르기: 원본에 덮어쓰기(쓸 수 있을 때) 또는 새 파일 */
    private void chooseSave(SaveWriter writer){
        if(current==null||currentUri==null){toast(tr("문서를 다시 열어 주세요."));return;}
        final Uri target=currentUri;final String n=name;final File src=current;
        ArrayList<String> l=new ArrayList<>();ArrayList<Runnable> a=new ArrayList<>();
        if(writable(target)){l.add(tr("원본 파일에 저장"));a.add(()->dialog().setTitle(tr("원본 파일에 저장할까요?")).setMessage(trf("‘%s’ 파일을 고친 내용으로 바꿔요. 저장 전 원본은 앱 안에 한 부 보관해요.",n)+(ext.equals("hwp")?tr("\n\n한글(HWP) 저장은 처음 쓰는 기능이라, 중요한 문서는 ‘새 파일로 저장’을 먼저 써 보세요."):"")).setNegativeButton(tr("취소"),null).setPositiveButton(tr("저장"),(d,x)->runSave(writer,src,target,n)).show());}
        l.add(tr("새 파일로 저장"));a.add(()->runSave(writer,src,null,n));
        menuSheet(tr("저장"),l,a,-1);
    }
    private void runSave(SaveWriter writer,File src,Uri target,String n){
        setStatus(tr("저장하는 중…"));
        worker.execute(()->{File tmp=null;try{tmp=File.createTempFile("save-",".bin",getCacheDir());try(OutputStream out=new FileOutputStream(tmp)){writer.write(out);}
                final File ready=tmp;runOnUiThread(()->{if(target!=null){backupOriginal(src,n);finishSave(ready,target,n);}else saveAs(ready,n);});}
            catch(Exception|LinkageError ex){if(tmp!=null)tmp.delete();runOnUiThread(()->{setStatus("");dialog().setTitle(tr("저장하지 못했어요")).setMessage(ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage()).setPositiveButton(tr("확인"),null).show();});}});
    }
    private void saveAs(File tmp,String n){
        pendingSave=tmp;String base=n.replaceFirst("(?i)\\.(hwpx?|docx?|md|markdown|txt)$","");String e=ext.isEmpty()?"":"."+ext;pendingName=base+" ("+tr("수정")+")"+e;
        Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mimeFor(ext));i.putExtra(Intent.EXTRA_TITLE,pendingName);
        try{startActivityForResult(i,SAVE_AS);}catch(Exception x){pendingSave=null;tmp.delete();toast(tr("저장 위치를 고를 수 없어요."));setStatus("");}
    }
    private void backupOriginal(File src,String n){if(src==null||!src.isFile())return;File dir=new File(getFilesDir(),"edit-backup");dir.mkdirs();File[] old=dir.listFiles();if(old!=null&&old.length>20){Arrays.sort(old,Comparator.comparingLong(File::lastModified));for(int i=0;i<old.length-20;i++)old[i].delete();}copy(src,new File(dir,System.currentTimeMillis()+"-"+n.replaceAll("[\\\\/:*?\"<>|]","_")));}
    private static void copy(File a,File b){try(InputStream in=new FileInputStream(a);OutputStream out=new FileOutputStream(b)){byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;)out.write(buf,0,n);}catch(IOException ignored){}}
    private void finishSave(File tmp,Uri target,String n){
        worker.execute(()->{try{
                if("file".equals(target.getScheme())){File f=new File(target.getPath());File part=new File(f.getPath()+".saving");try(InputStream in=new FileInputStream(tmp);OutputStream out=new FileOutputStream(part)){byte[] b=new byte[32768];for(int k;(k=in.read(b))!=-1;)out.write(b,0,k);}if(!part.renameTo(f)){part.delete();throw new IOException(tr("파일을 바꾸지 못했어요."));}}
                else{OutputStream out;try{out=getContentResolver().openOutputStream(target,"wt");}catch(Exception e){out=getContentResolver().openOutputStream(target,"w");}if(out==null)throw new IOException(tr("저장할 수 없는 위치예요."));try(InputStream in=new FileInputStream(tmp);OutputStream o=out){byte[] b=new byte[32768];for(int k;(k=in.read(b))!=-1;)o.write(b,0,k);}}
                tmp.delete();
                runOnUiThread(()->{toast(tr("저장했어요."));editing=false;textEditing=false;String shown=target.equals(currentUri)?n:filename(target);openKnown(target,shown,"");});
            }catch(Exception ex){tmp.delete();runOnUiThread(()->{setStatus("");dialog().setTitle(tr("저장하지 못했어요")).setMessage((ex.getMessage()==null?ex.getClass().getSimpleName():ex.getMessage())+tr("\n\n‘새 파일로 저장’을 써 보세요.")).setPositiveButton(tr("확인"),null).show();});}});
    }
    private boolean writable(Uri u){
        if(u==null)return false;if("file".equals(u.getScheme()))return new File(u.getPath()).canWrite();
        try{return checkUriPermission(u,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;}catch(Exception e){return false;}
    }
    private static String mimeFor(String e){switch(e){case "pdf":return "application/pdf";case "doc":return "application/msword";case "hwp":return "application/x-hwp";case "hwpx":return "application/hwp+zip";case "docx":return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";case "md":return "text/markdown";case "txt":return "text/plain";default:return "application/octet-stream";}}
    /** 현재 열린 문서의 사본을 기존 메뉴 시트에서 공유한다 */
    private void shareCurrent(){if(current==null){toast(tr("문서를 다시 열어 주세요."));return;}final File source=current;final String n=name,e=ext;menuSheet(tr("공유"),Arrays.asList(tr("다른 앱으로 열기"),tr("카톡 등으로 공유")),Arrays.asList(()->shareFrom(source,null,n,e,false),()->shareFrom(source,null,n,e,true)),-1);}
    private void shareItem(DocumentIndex.Item x,boolean share){shareFrom(null,x.uri,x.name,x.ext,share);}
    /** 목록 공유는 원본 접근 실패를 숨기지 않는다. 열린 문서는 이미 읽은 사본을 사용 */
    private void shareFrom(File source,Uri u,String fileName,String format,boolean share){
        worker.execute(()->{try(InputStream in=source!=null?new FileInputStream(source):shareSource(u)){File ready=shareCopy(in,fileName,format);runOnUiThread(()->{if(!destroyed)shareFile(ready,fileName,format,share);});}
            catch(Exception e){runOnUiThread(()->{if(!destroyed)toast(tr("파일에 접근할 수 없거나 공유하지 못했어요."));});}});
    }
    private InputStream shareSource(Uri u)throws IOException{if(u==null)throw new IOException();if("file".equals(u.getScheme()))return new FileInputStream(new File(u.getPath()));if(!"content".equals(u.getScheme()))throw new IOException();InputStream in=getContentResolver().openInputStream(u);if(in==null)throw new IOException();return in;}
    /** 매번 별도 폴더에 원본 이름을 보존한다. 같은 이름의 다른 문서도 덮어쓰지 않는다 */
    private File shareCopy(InputStream in,String fileName,String format)throws IOException{
        String base=fileName==null?"":fileName.replace('/','_').replace('\\','_').replace('\0','_');
        if(base.trim().isEmpty()||base.equals(".")||base.equals(".."))base="document";
        if(DocumentIndex.ext(base).isEmpty())base=base+"."+(format.isEmpty()?"bin":format);
        File dir=new File(new File(getCacheDir(),"share"),UUID.randomUUID().toString());if(!dir.mkdirs())throw new IOException();File out=new File(dir,base);
        try(OutputStream stream=new FileOutputStream(out)){byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;)stream.write(buf,0,n);}catch(IOException|RuntimeException e){out.delete();dir.delete();throw e;}return out;
    }
    private void shareFile(File f,String fileName,String format,boolean share){
        try{Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",f);String mime=mimeFor(format);Intent i=new Intent(share?Intent.ACTION_SEND:Intent.ACTION_VIEW);
            if(share){i.setType(mime);i.putExtra(Intent.EXTRA_STREAM,uri);i.putExtra(Intent.EXTRA_SUBJECT,fileName);i.putExtra(Intent.EXTRA_TITLE,fileName);}else i.setDataAndType(uri,mime);
            i.setClipData(ClipData.newRawUri(fileName,uri));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(Intent.createChooser(i,share?tr("공유"):tr("다른 앱으로 열기")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(Exception e){toast(tr("파일을 공유하거나 열 수 있는 앱을 찾지 못했어요."));}
    }
    /** 텍스트·마크다운 편집 화면 */
    private void textEditor(){
        if(current==null||content==null)return;String text;try{text=OfficeReader.decode(current);}catch(IOException e){toast(tr("파일을 읽지 못했어요."));return;}
        disposeWeb();content.removeAllViews();textEditing=true;
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);sc.setBackgroundColor(cCard);
        editor=new EditText(this);editor.setText(text);editor.setTag(text);editor.setGravity(Gravity.TOP|Gravity.START);editor.setBackground(null);editor.setTextColor(cLabel);editor.setTextSize(16);editor.setLineSpacing(0,1.35f);editor.setPadding(dp(18),dp(16),dp(18),dp(40));
        editor.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);editor.setHorizontallyScrolling(false);
        if(ext.equals("md"))editor.setTypeface(Typeface.MONOSPACE);
        sc.addView(editor,new FrameLayout.LayoutParams(-1,-2));content.addView(sc,new FrameLayout.LayoutParams(-1,-1));
        editControls();if(subtitle!=null)subtitle.setText(shortType(ext)+tr(" · 편집 중"));
    }

    // ───────────────────────── 목차 · 책갈피 ─────────────────────────
    private org.json.JSONArray marks(){try{return new org.json.JSONArray(getPreferences(0).getString("marks:"+currentUri,"[]"));}catch(Exception e){return new org.json.JSONArray();}}
    private void saveMarks(org.json.JSONArray a){getPreferences(0).edit().putString("marks:"+currentUri,a.toString()).apply();}
    private boolean pageBased(){return pdf!=null||(web!=null&&pagedOffice()&&officeCount>0);}
    private int pageNow(){return pdf!=null?page:Math.max(0,officePage-1);}
    private void goAnyPage(int i){if(pdf!=null){if(pdfGrid){pdfGrid=false;page=i;showPdf();}else goPage(i);}else chooseOfficePage(i);}
    private void marksSheet(){
        if(currentUri==null)return;LinearLayout body=column();Dialog[] ref=new Dialog[1];
        LinearLayout c=card(body,tr("책갈피"));
        if(pageBased()){
            int now=pageNow();actionRow(c,trf("＋ 지금 쪽(%s쪽)에 책갈피",now+1),cAccent,()->{if(ref[0]!=null)ref[0].dismiss();addMark(now);});
            org.json.JSONArray a=marks();List<org.json.JSONObject> list=new ArrayList<>();for(int i=0;i<a.length();i++){org.json.JSONObject o=a.optJSONObject(i);if(o!=null)list.add(o);}
            list.sort(Comparator.comparingInt(o->o.optInt("p")));
            for(org.json.JSONObject o:list){int pg=o.optInt("p");String nm=o.optString("n");
                listRow(c,nm.isEmpty()?trf("%s쪽",pg+1):nm,nm.isEmpty()?"":trf("%s쪽",pg+1),0,()->{if(ref[0]!=null)ref[0].dismiss();goAnyPage(pg);},()->dialog().setTitle(tr("책갈피를 지울까요?")).setMessage(nm.isEmpty()?trf("%s쪽",pg+1):nm+" · "+trf("%s쪽",pg+1)).setNegativeButton(tr("취소"),null).setPositiveButton(tr("지우기"),(d,w)->{org.json.JSONArray now2=marks(),out=new org.json.JSONArray();for(int i=0;i<now2.length();i++){org.json.JSONObject x=now2.optJSONObject(i);if(x!=null&&!(x.optInt("p")==pg&&x.optString("n").equals(nm)))out.put(x);}saveMarks(out);if(ref[0]!=null)ref[0].dismiss();toast(tr("책갈피를 지웠어요."));}).show());}
            if(list.isEmpty())note(c,tr("책갈피를 만들면 여기서 바로 그 쪽으로 갈 수 있어요. 길게 누르면 지워요."));
        }else note(c,tr("읽기 보기에는 쪽이 없어 책갈피를 쓸 수 없어요. 보기 설정에서 ‘쪽 보기’로 바꾸면 쓸 수 있어요."));
        if(web!=null){
            LinearLayout t=card(body,tr("목차"));TextView wait=text(tr("목차를 찾는 중…"),14,cSecondary,0);wait.setPadding(dp(16),dp(14),dp(16),dp(14));t.addView(wait);
            WebView w=web;w.evaluateJavascript("viewerToc()",v->{if(w!=web)return;t.removeAllViews();
                try{org.json.JSONArray toc=new org.json.JSONArray(decodeJs(v));
                    for(int i=0;i<toc.length();i++){org.json.JSONObject o=toc.getJSONObject(i);int pg=o.optInt("p",-1);String hid=o.optString("id");
                        listRow(t,o.optString("t"),pg>=0?String.valueOf(pg+1):"",Math.max(0,o.optInt("l",1)-1),()->{if(ref[0]!=null)ref[0].dismiss();if(pg>=0)goAnyPage(pg);else if(web!=null)web.evaluateJavascript("viewerGoHeading("+DocPages.jsString(hid)+")",null);},null);}
                    if(toc.length()==0)note(t,tr("이 문서에는 목차로 쓸 제목(개요·제목 스타일)이 없어요."));
                }catch(Exception e){note(t,tr("목차를 읽지 못했어요."));}});
        }else if(pdf!=null)note(card(body,tr("목차")),tr("PDF 문서 안의 목차는 아직 읽지 못해요. 모아보기로 쪽을 찾아 보세요."));
        ref[0]=sheet(pdf!=null?tr("책갈피"):tr("목차 · 책갈피"),body);
    }
    private void listRow(LinearLayout card,String left,String right,int indent,Runnable tap,Runnable longTap){
        LinearLayout r=row();r.setPadding(dp(16+indent*14),dp(6),dp(16),dp(6));r.setMinimumHeight(dp(48));r.setBackground(bounded());
        TextView a=text(left,16,cLabel,indent==0?1:0);a.setSingleLine(true);a.setEllipsize(TextUtils.TruncateAt.END);r.addView(a,weight(-2));
        if(!right.isEmpty()){TextView b=text(right,14,cSecondary,0);b.setPadding(dp(10),0,0,0);r.addView(b);}
        r.setContentDescription(left+(right.isEmpty()?"":", "+right));r.setOnClickListener(v->tap.run());if(longTap!=null)r.setOnLongClickListener(v->{longTap.run();return true;});addRow(card,r);
    }
    private void addMark(int pg){
        EditText f=new EditText(this);f.setSingleLine(true);f.setHint(tr("이름 (비워 두면 쪽 번호)"));FrameLayout box=new FrameLayout(this);box.setPadding(dp(20),dp(4),dp(20),0);box.addView(f);
        dialog().setTitle(trf("%s쪽 책갈피",pg+1)).setView(box).setNegativeButton(tr("취소"),null).setPositiveButton(tr("추가"),(d,w)->{try{org.json.JSONArray a=marks();a.put(new org.json.JSONObject().put("p",pg).put("n",f.getText().toString().trim()).put("t",System.currentTimeMillis()));saveMarks(a);toast(tr("책갈피를 추가했어요."));}catch(Exception ignored){}}).show();
    }

    // ───────────────────────── PDF 본문 검색 (안드로이드 15 이상) ─────────────────────────
    private void pdfSearch(){
        if(pdf==null||controls==null)return;
        if(Build.VERSION.SDK_INT<35){dialog().setTitle(tr("PDF 본문 검색")).setMessage(trf("PDF 글자 검색은 안드로이드 15 이상에서 쓸 수 있어요. 이 기기는 안드로이드 %s이에요.\n\n한글·워드·텍스트 문서의 본문 검색은 그대로 쓸 수 있어요.",Build.VERSION.RELEASE)).setPositiveButton(tr("확인"),null).show();return;}
        pdfSearchBar("");
    }
    private void pdfSearchBar(String start){
        controls.removeAllViews();
        LinearLayout box=row();box.setBackground(round(cFill,10));box.setPadding(dp(8),0,dp(4),0);
        ImageView mag=new ImageView(this);mag.setImageResource(R.drawable.ic_search);mag.setImageTintList(ColorStateList.valueOf(cSecondary));box.addView(mag,sq(16));
        EditText f=new EditText(this);f.setBackground(null);f.setSingleLine(true);f.setTextSize(16);f.setHint(tr("PDF에서 찾기"));f.setText(start);f.setTextColor(cLabel);f.setHintTextColor(cSecondary);f.setPadding(dp(6),0,dp(4),0);f.setImeOptions(EditorInfo.IME_ACTION_SEARCH);box.addView(f,weight(-1));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(36),1);bp.leftMargin=dp(8);controls.addView(box,bp);
        controls.addView(icon(R.drawable.ic_up,tr("이전 찾은 쪽"),cAccent,()->stepHit(-1)),sq(48));
        controls.addView(icon(R.drawable.ic_down,tr("다음 찾은 쪽"),cAccent,()->stepHit(1)),sq(48));
        controls.addView(textButton(tr("완료"),cAccent,()->{hideKeyboard(f);pdfQuery="";pdfHits=new ArrayList<>();showPdf();}));
        f.setOnEditorActionListener((v,a,e)->{hideKeyboard(v);String q=f.getText().toString().trim();if(!q.isEmpty())runPdfSearch(q);return true;});
        if(start.isEmpty()){f.requestFocus();f.post(()->{InputMethodManager imm=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);if(imm!=null)imm.showSoftInput(f,InputMethodManager.SHOW_IMPLICIT);});}
    }
    private void runPdfSearch(String q){
        if(pdf==null||Build.VERSION.SDK_INT<35)return;pdfQuery=q;pdfHits=new ArrayList<>();final int ep=pdfEpoch;final PdfRenderer r=pdf;final int n=pageCount;setStatus(tr("찾는 중…"));
        worker.execute(()->{ArrayList<Integer> hits=new ArrayList<>();
            for(int i=0;i<n;i++){if(ep!=pdfEpoch||!q.equals(pdfQuery))return;try(PdfRenderer.Page pg=r.openPage(i)){if(PdfText.count(pg,q)>0)hits.add(i);}catch(Throwable ignored){}
                if(i%25==24){final int done=i+1;runOnUiThread(()->{if(ep==pdfEpoch&&q.equals(pdfQuery))setStatus(trf("찾는 중… %s / %s쪽",done,n));});}}
            runOnUiThread(()->{if(ep!=pdfEpoch||!q.equals(pdfQuery))return;pdfHits=hits;
                if(hits.isEmpty()){setStatus(trf("‘%s’을(를) 찾지 못했어요",q));return;}
                pdfHitIdx=0;for(int i=0;i<hits.size();i++)if(hits.get(i)>=page){pdfHitIdx=i;break;}
                if(pdfList!=null&&pdfList.getAdapter() instanceof BaseAdapter)((BaseAdapter)pdfList.getAdapter()).notifyDataSetChanged();
                goPage(hits.get(pdfHitIdx));if(!continuous)render();pdfStatus();toast(trf("%s쪽에서 찾았어요.",hits.size()));});
        });
    }
    private void stepHit(int d){if(pdfHits.isEmpty())return;pdfHitIdx=(pdfHitIdx+d+pdfHits.size())%pdfHits.size();goPage(pdfHits.get(pdfHitIdx));pdfStatus();}
    /** 안드로이드 15(API 35)의 PDF 글자 검색. 이 클래스는 15 이상에서만 불린다. */
    private static final class PdfText{
        static int count(PdfRenderer.Page p,String q){return p.searchText(q).size();}
        static void paint(PdfRenderer.Page p,String q,Bitmap b){
            List<android.graphics.pdf.models.PageMatchBounds> ms=p.searchText(q);if(ms.isEmpty())return;
            Canvas c=new Canvas(b);Paint paint=new Paint();paint.setColor(0x66ffcc00);float sx=(float)b.getWidth()/p.getWidth(),sy=(float)b.getHeight()/p.getHeight();
            for(android.graphics.pdf.models.PageMatchBounds m:ms)for(RectF r:m.getBounds())c.drawRect(r.left*sx,r.top*sy,r.right*sx,r.bottom*sy,paint);
        }
    }
    private void togglePdfMode(){continuous=!continuous;putView("continuous",continuous);zoom=1;showPdf();toast(continuous?tr("세로 스크롤로 보기"):tr("한 쪽씩 보기: 옆으로 밀거나 화면 양쪽 끝을 눌러 넘겨요."));}

    // ───────────────────────── PDF 모아보기 ─────────────────────────
    private void pdfGridView(){
        if(pdf==null||!pdfGrid)return;final int ep=pdfEpoch;final PdfRenderer renderer=pdf;
        GridView g=new GridView(this);g.setNumColumns(GridView.AUTO_FIT);g.setColumnWidth(dp(104));g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);g.setHorizontalSpacing(dp(12));g.setVerticalSpacing(dp(16));g.setPadding(dp(14),dp(14),dp(14),dp(24));g.setClipToPadding(false);g.setBackgroundColor(deskColor());g.setSelector(new ColorDrawable(Color.TRANSPARENT));
        final int thumbW=dp(160);
        g.setAdapter(new BaseAdapter(){
            public int getCount(){return pageCount;}public Object getItem(int p){return p;}public long getItemId(int p){return p;}
            public View getView(int p,View recycled,ViewGroup parent){
                LinearLayout cell=recycled instanceof LinearLayout?(LinearLayout)recycled:null;ImageView pic;TextView num;
                if(cell==null){cell=column();cell.setGravity(Gravity.CENTER_HORIZONTAL);pic=new ImageView(MainActivity.this);pic.setScaleType(ImageView.ScaleType.FIT_CENTER);pic.setAdjustViewBounds(true);pic.setElevation(dp(1));cell.addView(pic,lp(-1,dp(140)));num=text("",12,cSecondary,1);num.setGravity(Gravity.CENTER);LinearLayout.LayoutParams np=lp(-1,-2);np.topMargin=dp(6);cell.addView(num,np);}
                else{pic=(ImageView)cell.getChildAt(0);num=(TextView)cell.getChildAt(1);}
                num.setText(String.valueOf(p+1));num.setTextColor(p==page?cAccent:cSecondary);
                GradientDrawable frame=round(nightPdf?0xff1c1c1e:0xffffffff,3);if(p==page)frame.setStroke(dp(3),cAccent);pic.setBackground(frame);pic.setPadding(p==page?dp(3):0,p==page?dp(3):0,p==page?dp(3):0,p==page?dp(3):0);
                Bitmap cached=thumbs.get(p);pic.setImageBitmap(cached);tint(pic);pic.setTag(p);
                if(cached==null){final ImageView target=pic;worker.execute(()->{if(ep!=pdfEpoch||!pdfGrid)return;try{Bitmap b=makePage(renderer,p,thumbW,0,1f,false);runOnUiThread(()->{if(ep!=pdfEpoch){b.recycle();return;}thumbs.put(p,b);if(Integer.valueOf(p).equals(target.getTag()))target.setImageBitmap(b);});}catch(Exception|OutOfMemoryError ignored){}});}
                cell.setContentDescription(trf("%s쪽",p+1));return cell;
            }
        });
        g.setOnItemClickListener((parent,v,p,id)->{page=p;pdfGrid=false;savePage();showPdf();});
        content.addView(g,new FrameLayout.LayoutParams(-1,-1));g.setSelection(page);
        setStatus(trf("총 %s쪽",pageCount));
    }

    // ───────────────────────── 보기 설정 ─────────────────────────
    private void settings(){
        LinearLayout body=column();boolean isPdf=pdf!=null,office=web!=null,home=currentUri==null;Dialog[] ref=new Dialog[1];
        TextView intro=text(home?tr("새로 여는 문서는 이 설정으로 열려요. 문서 안에서 바꾼 설정은 그 문서에만 남아요."):customView()?tr("이 문서에만 따로 맞춘 설정이에요. 다른 문서에는 영향이 없어요."):tr("여기서 바꾸면 이 문서에만 적용돼요. 다른 문서는 기본 설정으로 열려요."),13,cSecondary,0);
        intro.setLineSpacing(0,1.2f);intro.setPadding(dp(20),dp(2),dp(20),dp(10));body.addView(intro);
        if(isPdf||home){
            LinearLayout c=card(body,"PDF");
            segmentRow(c,tr("넘기는 방식"),new String[]{tr("세로 스크롤"),tr("한 쪽씩")},continuous?0:1,i->{continuous=i==0;putView("continuous",continuous);zoom=1;if(pdf!=null)showPdf();});
            segmentRow(c,tr("화면 맞춤"),new String[]{tr("너비에 맞춤"),tr("쪽 전체 보기")},fitPage?1:0,i->{fitPage=i==1;putView("fitPage",fitPage);zoom=1;if(pdf!=null)showPdf();});
        }
        if(office||!isPdf||home){
            LinearLayout c=card(body,tr("한글 · 워드 · 텍스트 (글자 크기·줄 간격은 읽기 보기에 적용)"));
            LinearLayout r=row();r.setPadding(dp(16),dp(8),dp(12),dp(8));r.setMinimumHeight(dp(50));r.addView(text(tr("글자 크기"),16,cLabel,0),weight(-2));
            TextView value=text(textZoom+"%",15,cSecondary,0);value.setGravity(Gravity.CENTER);
            TextView minus=stepButton(L.en?"A":"가",13,tr("글자 작게")),plus=stepButton(L.en?"A":"가",19,tr("글자 크게"));
            minus.setOnClickListener(v->{changeText(-10);value.setText(textZoom+"%");});plus.setOnClickListener(v->{changeText(10);value.setText(textZoom+"%");});
            r.addView(minus,lp(dp(44),dp(34)));r.addView(value,lp(dp(58),-2));r.addView(plus,lp(dp(44),dp(34)));addRow(c,r);
            float[] values={1.3f,1.65f,2.0f};int sel=1;for(int i=0;i<values.length;i++)if(Math.abs(lineSpacing-values[i])<.05f)sel=i;
            segmentRow(c,tr("줄 간격"),new String[]{tr("좁게"),tr("보통"),tr("넓게")},sel,i->{lineSpacing=values[i];putView("lineSpacing",lineSpacing);if(web!=null)reflowOffice();});
            segmentRow(c,tr("한글·워드 보기 방식"),new String[]{tr("쪽 보기"),tr("읽기 보기")},officePaged?0:1,i->{officePaged=i==0;putView("officePaged",officePaged);if(web!=null)showOffice();});
            segmentRow(c,tr("쪽 넘기기"),new String[]{tr("세로 스크롤"),tr("한 쪽씩")},officeSingle?1:0,i->{officeSingle=i==1;putView("officeSingle",officeSingle);if(web!=null&&pagedOffice()){web.evaluateJavascript("viewerMode('"+(officeSingle?"single":"scroll")+"');viewerGo("+(officePage-1)+")",null);officeControls();}});
            segmentRow(c,tr("문서 화면 맞춤"),new String[]{tr("너비에 맞춤"),tr("쪽 전체 보기"),tr("실제 크기")},Math.max(0,Math.min(2,officeFit)),i->{officeFit=i;putView("officeFit",officeFit);if(web!=null)web.evaluateJavascript("viewerFit("+officeFit+")",null);});
            note(c,tr("쪽 보기는 문서의 용지·여백·서식을 따라 쪽을 나눠요. 한글·워드와 줄·쪽 나뉘는 위치가 조금 다를 수 있어요."));
            switchRow(c,tr("표를 화면 너비에 맞춤 (읽기 보기)"),tableFit,v->{tableFit=v;putView("tableFit",v);if(web!=null)showOffice();});
        }
        LinearLayout g=card(body,tr("공통"));
        segmentRow(g,tr("문서 배경"),new String[]{tr("기본"),tr("세피아"),tr("회색"),tr("야간")},paperTone,i->{paperTone=i;nightPdf=i==3;putView("paperTone",i);refreshDocument();});
        switchRow(g,tr("화면 켜짐 유지"),keepOn,v->{keepOn=v;getPreferences(0).edit().putBoolean("keepOn",v).apply();if(v&&currentUri!=null)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);});
        switchRow(g,tr("마지막으로 본 쪽 기억"),restorePosition,v->{restorePosition=v;getPreferences(0).edit().putBoolean("restorePosition",v).apply();});
        if(currentUri==null)switchRow(g,tr("다크 모드"),dark,v->{dark=v;getPreferences(0).edit().putBoolean("dark",v).apply();if(ref[0]!=null)ref[0].dismiss();home();});
        else actionRow(g,full?tr("도구 모음 표시"):tr("전체 화면으로 보기"),cAccent,()->{if(ref[0]!=null)ref[0].dismiss();toggleFull();});
        if(home)actionRow(g,tr("처음 상태로 되돌리기"),RED,()->dialog().setTitle(tr("기본 보기 설정을 처음 상태로 되돌릴까요?")).setNegativeButton(tr("취소"),null).setPositiveButton(tr("되돌리기"),(d,w)->{if(ref[0]!=null)ref[0].dismiss();resetView();}).show());
        else{
            LinearLayout doc=card(body,tr("이 문서"));
            actionRow(doc,tr("지금 설정을 기본값으로 저장"),cAccent,()->{if(ref[0]!=null)ref[0].dismiss();saveAsDefault();});
            if(customView())actionRow(doc,tr("기본값으로 되돌리기"),RED,()->{if(ref[0]!=null)ref[0].dismiss();clearDocView();});
        }
        ref[0]=sheet(home?tr("기본 보기 설정"):tr("보기 설정"),body);
    }
    // 보기 설정: 홈에서 바꾸면 기본값, 문서 안에서 바꾸면 그 문서에만 남는다
    private static final String[] VIEW_KEYS={"continuous","fitPage","paperTone","textZoom","lineSpacing","officePaged","officeSingle","tableFit","officeFit"};
    private String viewKey(String n){return "d."+n+":"+currentUri;}
    private void putView(String n,Object v){SharedPreferences.Editor e=getPreferences(0).edit();String k=currentUri==null?n:viewKey(n);if(v instanceof Boolean)e.putBoolean(k,(Boolean)v);else if(v instanceof Integer)e.putInt(k,(Integer)v);else if(v instanceof Float)e.putFloat(k,(Float)v);e.apply();}
    private boolean viewBool(SharedPreferences p,String n,boolean d){d=p.getBoolean(n,d);try{return currentUri==null?d:p.getBoolean(viewKey(n),d);}catch(ClassCastException e){return d;}}
    private int viewInt(SharedPreferences p,String n,int d){d=p.getInt(n,d);try{return currentUri==null?d:p.getInt(viewKey(n),d);}catch(ClassCastException e){return d;}}
    private float viewFloat(SharedPreferences p,String n,float d){d=p.getFloat(n,d);try{return currentUri==null?d:p.getFloat(viewKey(n),d);}catch(ClassCastException e){return d;}}
    private void loadView(){
        SharedPreferences p=getPreferences(0);
        continuous=viewBool(p,"continuous",true);fitPage=viewBool(p,"fitPage",false);paperTone=Math.max(0,Math.min(3,viewInt(p,"paperTone",p.getBoolean("nightPdf",false)?3:0)));nightPdf=paperTone==3;
        textZoom=Math.max(60,Math.min(250,viewInt(p,"textZoom",100)));lineSpacing=viewFloat(p,"lineSpacing",1.65f);officePaged=viewBool(p,"officePaged",true);officeSingle=viewBool(p,"officeSingle",false);tableFit=viewBool(p,"tableFit",true);officeFit=Math.max(0,Math.min(2,viewInt(p,"officeFit",0)));
    }
    private boolean customView(){if(currentUri==null)return false;SharedPreferences p=getPreferences(0);for(String k:VIEW_KEYS)if(p.contains(viewKey(k)))return true;return false;}
    private void clearDocView(){if(currentUri==null)return;SharedPreferences.Editor e=getPreferences(0).edit();for(String k:VIEW_KEYS)e.remove(viewKey(k));e.apply();loadView();zoom=1;refreshDocument();toast(tr("이 문서를 기본 보기 설정으로 되돌렸어요."));}
    private void saveAsDefault(){SharedPreferences.Editor e=getPreferences(0).edit();e.putBoolean("continuous",continuous).putBoolean("fitPage",fitPage).putInt("paperTone",paperTone).putBoolean("nightPdf",nightPdf).putInt("textZoom",textZoom).putFloat("lineSpacing",lineSpacing).putBoolean("officePaged",officePaged).putBoolean("officeSingle",officeSingle).putBoolean("tableFit",tableFit).putInt("officeFit",officeFit);
        if(currentUri!=null)for(String k:VIEW_KEYS)e.remove(viewKey(k));e.apply();toast(tr("지금 설정을 기본값으로 저장했어요."));}
    private void note(LinearLayout card,String s){TextView t=text(s,13,cSecondary,0);t.setLineSpacing(0,1.2f);t.setPadding(dp(16),dp(10),dp(16),dp(10));addRow(card,t);}
    private void refreshDocument(){if(pdf!=null){thumbs.evictAll();showPdf();}else if(web!=null)showOffice();}
    private void resetView(){
        SharedPreferences.Editor e=getPreferences(0).edit();for(String k:VIEW_KEYS)e.remove(k);e.remove("nightPdf").remove("keepOn").remove("restorePosition").apply();
        keepOn=false;restorePosition=true;zoom=1;loadView();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);refreshDocument();toast(tr("보기 설정을 처음 상태로 되돌렸어요."));
    }
    private TextView stepButton(String s,float size,String desc){TextView t=text(s,size,cLabel,1);t.setGravity(Gravity.CENTER);t.setBackground(pressable(round(cFill,8)));t.setContentDescription(desc);return t;}
    private void toggleFull(){if(bar==null||toolbar==null)return;full=!full;bar.setVisibility(full?View.GONE:View.VISIBLE);toolbar.setVisibility(full?View.GONE:View.VISIBLE);if(full){getWindow().getDecorView().setSystemUiVisibility(5894);toast(tr("화면 가운데를 한 번 누르면 도구 모음이 다시 보여요."));}else applySystemBars();}

    // ───────────────────────── PDF ─────────────────────────
    private void pdfStatus(){if(pdf==null)return;if(pdfGrid)return;setStatus((page+1)+" / "+pageCount+(Math.abs(zoom-1f)>.01f?" · "+Math.round(zoom*100)+"%":"")+(pdfHits.isEmpty()?"":" · "+tr("찾은 쪽")+" "+(pdfHitIdx+1)+"/"+pdfHits.size()),!pdfHits.isEmpty());if(subtitle!=null)subtitle.setText("PDF · "+trf("총 %s쪽",pageCount)+" · "+(continuous?tr("세로 스크롤"):tr("한 쪽씩")));}
    private void showPdf(){if(pdf==null||controls==null)return;pdfEpoch++;busy=false;content.removeAllViews();controls.removeAllViews();pdfList=null;if(image!=null){image.setImageDrawable(null);image=null;}if(bitmap!=null){bitmap.recycle();bitmap=null;}
        if(pdfGrid){closeBar(tr("모아보기 · 쪽을 누르면 그 쪽으로 가요"),()->{pdfGrid=false;showPdf();});content.post(this::pdfGridView);return;}
        if(!pdfQuery.isEmpty()){pdfSearchBar(pdfQuery);}
        else{tool(R.drawable.ic_pages,tr("모아보기"),tr("쪽 모아보기"),()->{pdfGrid=true;showPdf();});modeTool(!continuous,this::togglePdfMode);
        tool(R.drawable.ic_search,tr("검색"),tr("본문 검색"),this::pdfSearch);tool(R.drawable.ic_goto,tr("쪽 이동"),tr("쪽 번호로 이동"),this::jump);tool(R.drawable.ic_bookmark,tr("책갈피"),tr("책갈피"),this::marksSheet);}
        final int wanted=page;final int ep=pdfEpoch;content.post(()->{if(ep!=pdfEpoch||pdf==null)return;if(continuous){pdfList=new ListView(this);pdfList.setDivider(null);pdfList.setDividerHeight(dp(2));pdfList.setSelector(new ColorDrawable(Color.TRANSPARENT));pdfList.setBackgroundColor(deskColor());pdfList.setAdapter(new PdfAdapter(ep));content.addView(pdfList,new FrameLayout.LayoutParams(-1,-1));int off=restorePosition&&currentUri!=null&&wanted==getPreferences(0).getInt(pageKey(),-1)?getPreferences(0).getInt("off:"+currentUri,0):0;pdfList.setSelectionFromTop(wanted,Math.min(0,off));pdfList.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){if(state==SCROLL_STATE_IDLE)savePage();}public void onScroll(AbsListView v,int first,int visible,int total){if(ep==pdfEpoch&&visible>0){page=first;pdfStatus();}}});}else{vertical=new ScrollView(this);vertical.setFillViewport(true);horizontal=new HorizontalScrollView(this);horizontal.setFillViewport(true);image=new ImageView(this);image.setScaleType(ImageView.ScaleType.FIT_CENTER);horizontal.addView(image,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));vertical.addView(horizontal,new ScrollView.LayoutParams(-1,-2));content.addView(vertical,new FrameLayout.LayoutParams(-1,-1));attachPdfGesture(image,true);render();}pdfStatus();});
    }
    private void move(int d){int n=Math.max(0,Math.min(pageCount-1,page+d));if(n==page)return;goPage(n);}
    private void goPage(int n){if(n<0||n>=pageCount)return;if(!continuous&&busy)return;page=n;if(continuous){if(pdfList!=null)pdfList.setSelection(n);pdfStatus();}else render();savePage();}
    private void jump(){LinearLayout l=column();l.setPadding(dp(20),dp(4),dp(20),0);EditText e=new EditText(this);e.setInputType(2);e.setText(String.valueOf(page+1));e.selectAll();l.addView(e);SeekBar seek=new SeekBar(this);seek.setMax(Math.max(0,pageCount-1));seek.setProgress(page);l.addView(seek);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean user){if(user)e.setText(String.valueOf(v+1));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});dialog().setTitle(tr("쪽 이동")+" · "+trf("총 %s쪽",pageCount)).setView(l).setPositiveButton(tr("이동"),(d,w)->{try{int n=Integer.parseInt(e.getText().toString())-1;if(n>=0&&n<pageCount)goPage(n);else toast(tr("쪽 번호를 확인하세요."));}catch(Exception x){toast(tr("쪽 번호를 입력하세요."));}}).setNegativeButton(tr("취소"),null).show();}
    private void resize(float d){zoom=Math.max(.75f,Math.min(3f,zoom+d));showPdf();}
    private void attachPdfGesture(ImageView v,boolean single){
        final float[] pending={zoom};final boolean[] scaled={false};
        ScaleGestureDetector pinch=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScaleBegin(ScaleGestureDetector d){pending[0]=zoom;scaled[0]=true;v.getParent().requestDisallowInterceptTouchEvent(true);return true;}public boolean onScale(ScaleGestureDetector d){pending[0]=Math.max(.75f,Math.min(3f,pending[0]*d.getScaleFactor()));return true;}public void onScaleEnd(ScaleGestureDetector d){zoom=pending[0];showPdf();}});
        GestureDetector gesture=new GestureDetector(this,new GestureDetector.SimpleOnGestureListener(){public boolean onDown(MotionEvent e){return true;}public boolean onSingleTapConfirmed(MotionEvent e){if(scaled[0])return true;if(single&&zoom<=1.05f&&v.getWidth()>0){float x=e.getX()/v.getWidth();if(x<.25f){move(-1);return true;}if(x>.75f){move(1);return true;}}toggleFull();return true;}public boolean onDoubleTap(MotionEvent e){zoom=zoom>1.2f?1f:2f;showPdf();return true;}public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){if(single&&!scaled[0]&&zoom<=1.05f&&a!=null&&b!=null&&Math.abs(b.getX()-a.getX())>dp(45)&&Math.abs(vx)>Math.abs(vy)){move(vx<0?1:-1);return true;}return false;}});
        v.setOnTouchListener((view,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN)scaled[0]=false;if(event.getPointerCount()>1)v.getParent().requestDisallowInterceptTouchEvent(true);else if(single&&zoom<=1.05f&&event.getActionMasked()==MotionEvent.ACTION_MOVE)v.getParent().requestDisallowInterceptTouchEvent(true);pinch.onTouchEvent(event);gesture.onTouchEvent(event);return true;});
    }
    private void tint(ImageView v){
        if(paperTone==3){float[] m={-1,0,0,0,255,0,-1,0,0,255,0,0,-1,0,255,0,0,0,1,0};v.setColorFilter(new ColorMatrixColorFilter(m));}
        else if(paperTone==1){float[] m={.94f,0,0,0,0,0,.89f,0,0,0,0,0,.78f,0,0,0,0,0,1,0};v.setColorFilter(new ColorMatrixColorFilter(m));}
        else if(paperTone==2){float[] m={.9f,0,0,0,0,0,.9f,0,0,0,0,0,.9f,0,0,0,0,0,1,0};v.setColorFilter(new ColorMatrixColorFilter(m));}
        else v.clearColorFilter();
    }
    private int deskColor(){return paperTone==3||(paperTone==0&&dark)?0xff000000:paperTone==1?0xffe3d7bf:paperTone==2?0xffcfcfd4:0xffe9e9ee;}
    private Bitmap makePage(PdfRenderer renderer,int p,int width,int height,float scale,boolean fit)throws Exception{
        try(PdfRenderer.Page pp=renderer.openPage(p)){double target=width;if(fit&&height>0)target=Math.min(target,(double)height*pp.getWidth()/pp.getHeight());int w=Math.max(1,Math.min(2400,(int)Math.round(target*scale)));int h=Math.max(1,Math.round((float)w*pp.getHeight()/pp.getWidth()));if((long)w*h>5000000){double f=Math.sqrt(5000000d/((long)w*h));w=Math.max(1,(int)(w*f));h=Math.max(1,(int)(h*f));}Bitmap made=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);try{made.eraseColor(Color.WHITE);pp.render(made,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);String q=pdfQuery;if(!q.isEmpty()&&Build.VERSION.SDK_INT>=35)try{PdfText.paint(pp,q,made);}catch(Throwable ignored){}return made;}catch(Exception|OutOfMemoryError x){made.recycle();throw x;}}
    }
    private void render(){if(pdf==null||busy||image==null)return;busy=true;final PdfRenderer renderer=pdf;final int ep=pdfEpoch,p=page,w=Math.max(100,content.getWidth()),h=content.getHeight();final float z=zoom;final boolean fit=fitPage||!continuous;worker.execute(()->{try{if(ep!=pdfEpoch)return;Bitmap result=makePage(renderer,p,w,h,z,fit);runOnUiThread(()->{if(ep!=pdfEpoch||destroyed||image==null){result.recycle();return;}busy=false;Bitmap old=bitmap;bitmap=result;tint(image);image.setImageBitmap(result);image.setLayoutParams(new FrameLayout.LayoutParams(result.getWidth(),result.getHeight(),Gravity.CENTER));if(old!=null)old.recycle();vertical.scrollTo(0,0);horizontal.scrollTo(0,0);pdfStatus();});}catch(Exception|OutOfMemoryError ex){runOnUiThread(()->{if(ep==pdfEpoch){busy=false;setStatus(tr("쪽을 표시할 수 없어요"));}});}});}
    /** 연속 보기의 한 쪽. 쪽 번호는 쪽 아래쪽에 반투명으로 겹쳐 둔다 */
    private final class PdfRow extends FrameLayout{
        final ImageView pic;final TextView caption;final HorizontalScrollView scroll;volatile int token;
        PdfRow(){super(MainActivity.this);setPadding(dp(6),dp(2),dp(6),dp(2));scroll=new HorizontalScrollView(MainActivity.this);scroll.setFillViewport(true);pic=new ImageView(MainActivity.this);pic.setScaleType(ImageView.ScaleType.FIT_CENTER);pic.setElevation(dp(1));scroll.addView(pic,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));addView(scroll,new FrameLayout.LayoutParams(-1,-2));
            caption=label("",11,0xe6ffffff);caption.setGravity(Gravity.CENTER);caption.setPadding(dp(8),dp(2),dp(8),dp(2));caption.setBackground(round(0x59000000,10));caption.setElevation(dp(2));caption.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams cl=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);cl.bottomMargin=dp(8);addView(caption,cl);attachPdfGesture(pic,false);}
    }
    private final class PdfAdapter extends BaseAdapter{
        final int ep;final PdfRenderer renderer;final int w,h;final float scale;final boolean fit;
        PdfAdapter(int e){ep=e;renderer=pdf;w=Math.max(100,content.getWidth()-dp(12));h=content.getHeight()-dp(8);scale=zoom;fit=fitPage;}
        public int getCount(){return pageCount;}public Object getItem(int p){return p;}public long getItemId(int p){return p;}
        public View getView(int p,View recycled,ViewGroup parent){PdfRow row=recycled instanceof PdfRow?(PdfRow)recycled:new PdfRow();int id=++row.token;row.pic.setImageDrawable(null);row.pic.setBackgroundColor(nightPdf?0xff1c1c1e:0xfffafafa);int estimate=fit?Math.min(h,(int)(w*1.414f)):(int)(w*1.414f);row.pic.setLayoutParams(new FrameLayout.LayoutParams(Math.min(w,(int)(w*scale)),Math.max(dp(160),(int)(estimate*scale)),Gravity.CENTER));row.caption.setText((p+1)+" / "+pageCount);row.scroll.scrollTo(0,0);
            worker.execute(()->{if(ep!=pdfEpoch||id!=row.token)return;try{Bitmap result=makePage(renderer,p,w,h,scale,fit);runOnUiThread(()->{if(ep!=pdfEpoch||id!=row.token||destroyed){result.recycle();return;}tint(row.pic);row.pic.setImageBitmap(result);row.pic.setLayoutParams(new FrameLayout.LayoutParams(result.getWidth(),result.getHeight(),Gravity.CENTER));});}catch(Exception|OutOfMemoryError ex){runOnUiThread(()->{if(ep==pdfEpoch&&id==row.token)row.caption.setText((p+1)+" · "+tr("표시 실패"));});}});return row;}
    }

    private static String tr(String s){return L.t(s);}
    private static String trf(String s,Object... a){return String.format(Locale.ROOT,L.t(s),a);}
    private static String[] trAll(String[] a){String[] o=new String[a.length];for(int i=0;i<a.length;i++)o[i]=L.t(a[i]);return o;}
    private void toast(String t){Toast.makeText(this,t,Toast.LENGTH_SHORT).show();}
    @Override public void onBackPressed(){if(full){toggleFull();return;}if(pdfGrid){pdfGrid=false;showPdf();return;}if(officeGrid){closeOfficeGrid();return;}if(editing||textEditing){cancelEdit();return;}if(currentUri!=null){home();return;}if(homeFolder!=null){homeFolder=null;home();return;}if(homeTab!=0){homeTab=0;homeSort=0;home();return;}super.onBackPressed();}
    @Override protected void onResume(){super.onResume();if(libraryList!=null&&!indexScope().equals(indexedScope)){invalidateIndex();home();}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==STORAGE&&libraryList!=null&&!indexScope().equals(indexedScope)){invalidateIndex();home();}}
    @Override protected void onPause(){savePage();super.onPause();}
    @Override protected void onDestroy(){destroyed=true;indexEpoch++;release();disposeWeb();super.onDestroy();worker.shutdown();indexWorker.shutdownNow();}
}
