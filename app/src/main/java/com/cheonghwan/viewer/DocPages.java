package com.cheonghwan.viewer;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 한글·워드·텍스트 본문 HTML을 쪽(sheet)으로 나눠 보여 주는 페이지.
 * 문서에 용지 정보(#docpage)가 있으면 그 크기·여백·머리말·꼬리말로 쪽을 만든다.
 * 보기 방식: 세로 스크롤(scroll) / 한 쪽씩(single) / 모아보기(grid). 편집 모드(editing)에서는 문단을 바로 고칠 수 있다.
 * 앱과의 연결은 viewer:// 주소 이동(모아보기에서 쪽 선택)과 evaluateJavascript 반환값뿐이며 자바 브리지는 쓰지 않는다.
 */
final class DocPages {
    /** 앱 안 assets 폴더. 글꼴을 여기서 읽으므로 인터넷(네트워크) 접근이 전혀 필요 없다. */
    static final String BASE="file:///android_asset/";
    private static final Pattern WIDTH=Pattern.compile("id='docpage'[^>]*data-w='([0-9.]+)'");

    /** tone: 0 기본, 1 세피아, 2 회색, 3 야간 */
    static String html(String body,int zoom,float line,int tone,boolean paged,boolean tableFit,boolean single){
        boolean dark=tone==3;
        String color=tone==3?"#e5e5ea":tone==1?"#4b3b2a":"#1c1c1e";
        String bg=tone==3?"#1c1c1e":tone==1?"#f4ecd8":tone==2?"#ececec":"#fff";
        String desk=tone==3?"#000":tone==1?"#e3d7bf":tone==2?"#cfcfd4":"#e9e9ee";
        double pageWidth=794;Matcher m=WIDTH.matcher(body.length()>4000?body.substring(0,4000):body);if(m.find())try{pageWidth=Double.parseDouble(m.group(1));}catch(Exception ignored){}
        String css=":root{--scale:"+(zoom/100.0)+";--line:"+line+";--paper:"+bg+";--ink:"+color+";--desk:"+desk+";--accent:"+(dark?"#0a84ff":"#0064e0")+";}"+
        """
        @font-face{font-family:'HwpSerif';src:url('fonts/NanumMyeongjo-Regular.ttf');font-weight:400}
        @font-face{font-family:'HwpSerif';src:url('fonts/NanumMyeongjo-Bold.ttf');font-weight:700}
        :root{--pw:794px;--ph:1123px;--pt:50px;--pb:55px;--pl:54px;--pr:54px;--ht:25px;--hh:20px;--fb:20px;--fh:25px;--gz:.3}
        *{box-sizing:border-box}html,body{margin:0;padding:0}body{font-family:sans-serif;color:var(--ink);background:var(--paper);font-size:calc(12pt * var(--scale));line-height:var(--line);overflow-wrap:anywhere;-webkit-text-size-adjust:100%;tab-size:4}
        #source{padding:18px}body.paged{background:var(--desk)}body.paged #source{display:none}#pages{display:none}body.paged #pages{display:block;padding:8px 0}
        .sheet{width:var(--pw);height:var(--ph);margin:0 auto 12px;position:relative;background:var(--paper);padding:var(--pt) var(--pr) var(--pb) var(--pl);box-shadow:0 1px 3px #0000001a,0 6px 20px #0000000f}
        .paper{height:calc(var(--ph) - var(--pt) - var(--pb));display:flow-root;overflow:hidden}.folio{position:absolute;bottom:calc(var(--fb) * .6);left:0;right:0;text-align:center;font:12px sans-serif;color:#8e8e93}
        body.nofolio .folio{display:none}
        .hdr,.ftr{position:absolute;left:var(--pl);right:var(--pr);overflow:hidden}.hdr{top:var(--ht);height:var(--hh)}.ftr{bottom:var(--fb);height:var(--fh);display:flex;flex-direction:column;justify-content:flex-end}
        .p{min-height:1em;margin:0 0 .35em;white-space:pre-wrap;overflow-wrap:anywhere}.plain{white-space:pre-wrap;tab-size:4}.p:empty:before{content:' ';white-space:pre}
        .hp{min-height:0}.hp:empty:before{content:'\\200b'}
        .ln{display:block;white-space:pre;text-indent:0;min-height:1px}.ln.first{text-indent:inherit}.ln:empty:before{content:'\\200b'}.hp.j .ln:not(.last),.hp.jd .ln{text-align-last:justify}.pagebreak.lb{display:none}
        body:not(.paged) .ln,body.editing .ln{display:inline;white-space:pre-wrap;line-height:inherit!important;transform:none!important;width:auto!important}
        table{border-collapse:collapse;max-width:100%;width:100%;table-layout:fixed;margin:5px 0 8px;white-space:normal}
        td,th{border:1px solid #9a9aa0;padding:5px;vertical-align:top;min-width:0;overflow-wrap:anywhere;word-break:normal}
        td .p,th .p{margin:0;min-height:0;white-space:pre-wrap}td table{margin:0}img{max-width:100%;height:auto}
        table.ht{margin:0;max-width:none}.gso img{max-width:none}.noimg{display:flex!important;align-items:center;justify-content:center;background:#8e8e931a;color:#8e8e93;font:12px sans-serif;border:1px dashed #c7c7cc}
        .eq{font-family:serif;font-style:italic}.pgno{white-space:nowrap}
        body:not(.paged):not(.editing) .hp{padding-left:0!important;padding-right:0!important;text-indent:0!important;line-height:var(--line)!important;margin:0 0 .35em!important}
        body:not(.paged):not(.editing) table.ht{width:100%!important}body:not(.paged):not(.editing) .gso{margin:6px 0!important;float:none!important;max-width:100%}
        body.wide table{table-layout:auto;width:max-content;max-width:none}body.wide td,body.wide th{min-width:40px}
        .sheet table{max-width:100%;width:100%;table-layout:fixed}.sheet td,.sheet th{min-width:0}.sheet table.ht{width:auto}
        pre{white-space:pre-wrap;padding:10px;background:#8e8e931a;border-radius:5px}code{font-family:monospace}blockquote{border-left:3px solid #c7c7cc;padding-left:12px;margin-left:0}h1,h2,h3{line-height:1.3;margin:.5em 0}a{color:var(--accent)}
        .pagebreak{margin:18px 0;padding:8px;text-align:center;border-block:1px solid #c7c7cc;color:#8e8e93;font:12px sans-serif}.pagebreak:after{content:'쪽 구분'}
        .sheet .pagebreak{display:none}p{margin:.4em 0}
        body.single #pages{display:flex!important;align-items:center;justify-content:center;min-height:100vh;padding:0}body.single .sheet{display:none;margin:0;flex:none}body.single .sheet.cur{display:block}
        body.grid #pages{display:flex!important;flex-wrap:wrap;justify-content:center;gap:14px;padding:14px 8px}body.grid .sheet{display:block;zoom:var(--gz);margin:0;cursor:pointer;outline:0 solid var(--accent)}body.grid .sheet.cur{outline-width:calc(4px / var(--gz))}
        body.grid .sheet:after{content:attr(data-n);position:absolute;left:0;right:0;bottom:calc(-60px);text-align:center;font:bold 40px sans-serif;color:#8e8e93}body.grid #pages .sheet{margin-bottom:70px}
        body.editing #source{display:block!important;max-width:var(--pw);margin:12px auto;padding:var(--pt) var(--pr) var(--pb) var(--pl);background:var(--paper);box-shadow:0 1px 3px #0000001a}body.editing #pages{display:none!important}body.editing{background:var(--desk)}
        body.editing .head{display:none}body.editing [data-k]{outline:1px dashed color-mix(in srgb,var(--accent) 45%,transparent);outline-offset:1px;border-radius:2px;cursor:text}body.editing [data-k]:focus{outline:2px solid var(--accent);background:color-mix(in srgb,var(--accent) 6%,transparent)}
        @media print{@page{size:A4;margin:0}html,body{background:#fff!important;color:#111!important;margin:0!important;padding:0!important}body.paged #pages{display:block;padding:0}.sheet{display:block!important;zoom:1!important;width:var(--pw);height:var(--ph);margin:0;box-shadow:none;background:#fff!important;color:#111!important;break-after:page;page-break-after:always}.sheet:after{display:none}.sheet:last-child{break-after:auto;page-break-after:auto}.paper{overflow:hidden}.folio{color:#666}body:not(.paged) #source{padding:15mm}.pagebreak{break-before:page;page-break-before:always}tr{break-inside:avoid;page-break-inside:avoid}thead{display:table-header-group}table{max-width:100%;width:100%;table-layout:fixed}td,th{min-width:0}body.wide table{width:100%;max-width:100%;table-layout:fixed}}
        """;
        if(tone==1)css+="@media screen{.hp span{color:inherit}}";
        if(dark)css+="@media screen{span,div.p{color:inherit!important}.hp span{background:none!important}}";
        String script="""
        (function(){
          const src=document.getElementById('source'), dest=document.getElementById('pages'), root=document.documentElement;
          let sheet,paper,count=0,limit=false,mode='scroll',cur=0,wasPaged=false;
          const info=document.getElementById('docpage');let pw=794,ph=1123,hdrT=null,ftrT=null,folio=true,exact=false;
          if(info){const d=info.dataset;const set=(k,v)=>{if(v)root.style.setProperty(k,v+'px');};
            if(d.w&&d.h){pw=parseFloat(d.w);ph=parseFloat(d.h);set('--pw',d.w);set('--ph',d.h);set('--pt',d.t);set('--pb',d.b);set('--pl',d.l);set('--pr',d.r);set('--ht',d.ht);set('--hh',d.hh);set('--fb',d.fb);set('--fh',d.fh);}
            folio=d.folio!=='0';exact=d.exact==='1';info.remove();}
          hdrT=document.getElementById('doc-header');ftrT=document.getElementById('doc-footer');if(hdrT)hdrT.remove();if(ftrT)ftrT.remove();
          if(info&&!folio)document.body.classList.add('nofolio');
          window.viewerEditable=!!src.querySelector('[data-k]')&&!(info&&info.dataset.editable==='0');
          function deco(box,t,n){if(!t)return;box.appendChild(t.content.cloneNode(true));for(const x of box.querySelectorAll('.pgno'))x.textContent=String(n);}
          function newPage(){if(count>=500){limit=true;return false;}sheet=document.createElement('section');sheet.className='sheet';paper=document.createElement('div');paper.className='paper';sheet.appendChild(paper);let f=document.createElement('div');f.className='folio';f.textContent=String(++count);sheet.appendChild(f);sheet.dataset.n=String(count);
            if(hdrT){let h=document.createElement('div');h.className='hdr';deco(h,hdrT,count);sheet.appendChild(h);}if(ftrT){let h=document.createElement('div');h.className='ftr';deco(h,ftrT,count);sheet.appendChild(h);}
            const n=count-1;sheet.addEventListener('click',()=>{if(mode==='grid')location.href='viewer://page/'+n;});dest.appendChild(sheet);return true;}
          function fits(){return paper.scrollHeight<=paper.clientHeight+2;}
          function empty(){return !paper.firstChild;}
          function wrapClone(n,fragment){let clone=n.cloneNode(false);clone.appendChild(fragment);return clone;}
          function fragments(n){if(n.nodeType!==1)return [n.cloneNode(true)];if(n.classList.contains('pagebreak'))return [null];let markers=Array.from(n.querySelectorAll('.pagebreak,table')).filter(m=>!m.parentElement.closest('table'));if(!markers.length)return [n.cloneNode(true)];let out=[],prev=null;for(const m of markers){let r=document.createRange();r.selectNodeContents(n);if(prev)r.setStartAfter(prev);r.setEndBefore(m);if(!r.collapsed)out.push(wrapClone(n,r.cloneContents()));out.push(m.classList.contains('pagebreak')?null:m.cloneNode(true));prev=m;}let r=document.createRange();r.selectNodeContents(n);r.setStartAfter(prev);if(!r.collapsed){let tail=wrapClone(n,r.cloneContents());if(prev.classList.contains('pagebreak')&&tail.style)tail.style.marginTop='0';out.push(tail);}return out;}
          function tableOnly(n){if(n.nodeType!==1)return null;if(n.tagName==='TABLE')return n;let ts=n.querySelectorAll('table');if(ts.length===1&&n.textContent.trim()===ts[0].textContent.trim())return ts[0];return null;}
          function place(n){if(limit||!n)return;paper.appendChild(n);if(fits())return;if(exact&&paper.scrollHeight<=paper.clientHeight*1.5)return;n.remove();if(!empty()){if(!newPage())return;paper.appendChild(n);if(fits())return;n.remove();}
            let t=tableOnly(n);if(t&&t.rows.length>1){splitTable(t);return;}if(n.nodeType===1&&!n.querySelector('table,img')&&n.textContent.length>80){splitText(n);return;}shrink(n);
          }
          function shrink(n){let box=document.createElement('div');box.appendChild(n);paper.appendChild(box);if(!fits()){let available=paper.clientHeight-(box.offsetTop-paper.offsetTop);let natural=box.scrollHeight;let ratio=Math.min(1,Math.max(0.03,available/Math.max(1,natural))*0.985);box.style.zoom=String(ratio);if(!fits())box.style.zoom=String(ratio*0.96);} }
          function splitTable(t){
            const rows=Array.from(t.rows);let groups=[],start=0,end=0;
            for(let i=0;i<rows.length;i++){end=Math.max(end,i);for(const c of rows[i].cells)end=Math.max(end,i+Math.max(1,c.rowSpan)-1);if(i>=end||i===rows.length-1){groups.push(rows.slice(start,i+1));start=i+1;}}
            let part=null,body=null,host=t.closest('.gso')?t.closest('.gso').cloneNode(false):null;
            function tableStart(){part=t.cloneNode(false);for(const child of t.children)if(child.tagName==='COLGROUP')part.appendChild(child.cloneNode(true));body=document.createElement('tbody');part.appendChild(body);paper.appendChild(part);}
            for(const group of groups){if(limit)return;if(!part)tableStart();const added=group.map(r=>r.cloneNode(true));added.forEach(r=>body.appendChild(r));if(fits())continue;added.forEach(r=>r.remove());if(!body.rows.length)part.remove();if(!empty()&&!newPage())return;tableStart();added.forEach(r=>body.appendChild(r));if(!fits()){part.remove();shrink(part);part=null;body=null;if(!newPage())return;}}
          }
          function textPoint(n,k){let w=document.createTreeWalker(n,NodeFilter.SHOW_TEXT);let x;while((x=w.nextNode())){if(k<=x.length)return [x,k];k-=x.length;}return [n,n.childNodes.length];}
          function piece(n,start,end){let a=textPoint(n,start),b=textPoint(n,end);let r=document.createRange();r.setStart(a[0],a[1]);r.setEnd(b[0],b[1]);return wrapClone(n,r.cloneContents());}
          function splitText(n){let total=n.textContent.length,at=0;while(at<total&&!limit){let lo=at+1,hi=total,best=at;while(lo<=hi){let mid=Math.floor((lo+hi)/2),test=piece(n,at,mid);paper.appendChild(test);let ok=fits();test.remove();if(ok){best=mid;lo=mid+1;}else hi=mid-1;}if(best===at){if(!empty()){if(!newPage())return;continue;}shrink(piece(n,at,total));return;}if(best<total&&best-at>30){let segment=n.textContent.slice(at,best);let space=segment.lastIndexOf(' ');if(space>segment.length*0.8)best=at+space+1;const code=n.textContent.charCodeAt(best-1);if(code>=55296&&code<=56319)best--; }let part=piece(n,at,best);if(at>0){part.style.textIndent='0';part.style.marginTop='0';}if(best<total)part.style.marginBottom='0';paper.appendChild(part);at=best;if(at<total&&!newPage())return;}}
          function normalizeTable(t){if(t.classList.contains('ht'))return;let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,cell.rowSpan),raw=cell.getAttribute('data-orig-width')||cell.style.width;if(raw){cell.setAttribute('data-orig-width',raw);let w=parseFloat(raw);if(w>0)for(let j=i;j<i+cs;j++)widths[j]=Math.max(widths[j]||0,w/cs);}for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);cell.style.width='';}active=active.map(x=>Math.max(0,(x||0)-1));}if(max>100||!max)return;let known=widths.filter(x=>x>0),fallback=known.length?known.reduce((a,b)=>a+b,0)/known.length:1,ws=Array.from({length:max},(_,i)=>widths[i]||fallback),sum=ws.reduce((a,b)=>a+b,0);for(const col of Array.from(t.children))if(col.tagName==='COLGROUP')col.remove();let cg=document.createElement('colgroup');for(const w of ws){let col=document.createElement('col');col.style.width=(w/sum*100)+'%';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          function htCols(t){if(t.dataset.cols)return;t.dataset.cols='1';let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,cell.rowSpan);if(cs===1&&cell.style.width)widths[i]=parseFloat(cell.style.width);for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);}active=active.map(x=>Math.max(0,(x||0)-1));}if(max>100||!max||widths.filter(x=>x>0).length<max)return;let cg=document.createElement('colgroup');for(let i=0;i<max;i++){let col=document.createElement('col');col.style.width=widths[i]+'pt';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          function fitLines(){const ls=Array.from(dest.querySelectorAll('.ln'));const m=ls.map(l=>[l.scrollWidth,l.clientWidth]);ls.forEach((l,i)=>{const [sw,cw]=m[i];if(cw>0&&sw>cw+1){const r=Math.max(.6,cw/sw);l.style.transformOrigin='0 0';l.style.transform='scaleX('+r.toFixed(4)+')';l.style.width=(100/r).toFixed(3)+'%';}});}
          function squeeze(){for(const sh of dest.children){const p=sh.querySelector('.paper');if(!p||p.scrollHeight<=p.clientHeight+2)continue;const r=Math.max(.5,p.clientHeight/p.scrollHeight);const box=document.createElement('div');while(p.firstChild)box.appendChild(p.firstChild);box.style.zoom=String(r*.995);p.appendChild(box);}}
          function fitSingle(){if(mode!=='single')return;const s=dest.children[cur];if(!s)return;let z=Math.min(1,(window.innerWidth-10)/pw,(window.innerHeight-16)/ph);s.style.zoom=String(z);}
          function gridZoom(){let w=window.innerWidth-16;let cols=w>1000?5:w>760?4:3;root.style.setProperty('--gz',String(Math.max(.08,(w-14*(cols+1))/cols/pw)));}
          function show(i){cur=Math.max(0,Math.min(Math.max(0,count-1),i));for(let k=0;k<dest.children.length;k++){dest.children[k].classList.toggle('cur',k===cur);if(mode!=='single')dest.children[k].style.zoom='';}
            if(mode==='single'){fitSingle();window.scrollTo(0,0);}else if(mode==='grid'){gridZoom();let t=dest.children[cur];if(t)t.scrollIntoView({block:'center'});}else{let t=dest.children[cur];if(t)t.scrollIntoView({block:'start'});}}
          function rebuild(paged,scale,line,wide){root.style.setProperty('--scale',String(scale));root.style.setProperty('--line',String(line));document.body.classList.toggle('wide',wide);document.body.classList.toggle('paged',paged);dest.replaceChildren();count=0;limit=false;
            for(const t of src.querySelectorAll('table.ht'))htCols(t);if(paged||!wide)for(const t of src.querySelectorAll('table'))normalizeTable(t);
            if(paged){newPage();for(const n of Array.from(src.childNodes)){for(const node of fragments(n)){if(limit)break;if(node===null){if(!empty())newPage();}else if(node.nodeType===1||node.textContent.trim())place(node);}if(limit)break;}if(limit){document.body.classList.remove('paged');dest.replaceChildren();count=0;}else if(count>1&&empty()){sheet.remove();count--;}if(!limit){fitLines();if(exact)squeeze();}}
            window.viewerCount=count;window.viewerLimit=limit;if(count)show(Math.min(cur,count-1));return count;}
          window.viewerRebuild=rebuild;
          window.viewerGo=function(i){show(i);return cur;};
          window.viewerMode=function(m){mode=m;document.body.classList.toggle('single',m==='single');document.body.classList.toggle('grid',m==='grid');show(cur);return cur;};
          window.viewerCurrent=function(){if(!count)return 0;if(mode==='single')return cur+1;let y=window.scrollY+Math.min(window.innerHeight/3,200),n=0;for(let k=0;k<dest.children.length;k++){if(dest.children[k].offsetTop<=y)n=k;else break;}cur=n;return n+1;};
          window.viewerEdit=function(on){const b=document.body;if(on){wasPaged=b.classList.contains('paged');b.classList.remove('paged','single','grid');b.classList.add('editing');for(const l of src.querySelectorAll('.ln')){l.replaceWith(...l.childNodes);}for(const b of src.querySelectorAll('.pagebreak.lb'))b.remove();for(const p of src.querySelectorAll('[data-k]')){p.contentEditable='true';p.spellcheck=false;if(p.dataset.orig===undefined)p.dataset.orig=p.innerText;}}
            else{b.classList.remove('editing');for(const p of src.querySelectorAll('[data-k]'))p.contentEditable='false';if(wasPaged)b.classList.add('paged');if(mode!=='scroll')window.viewerMode(mode);}return true;};
          window.viewerToc=function(){let out=[],seen=new Set();const scan=(root,page)=>{for(const h of root.querySelectorAll('[data-h]')){const id=h.dataset.hid;if(seen.has(id))continue;seen.add(id);let t=(h.innerText||h.textContent||'').replace(/\s+/g,' ').trim();if(!t)continue;out.push({t:t.slice(0,80),l:parseInt(h.dataset.h)||1,p:page,id:id});}};
            if(document.body.classList.contains('paged')&&count){for(let k=0;k<dest.children.length;k++)scan(dest.children[k],k);}else scan(src,-1);return JSON.stringify(out.slice(0,400));};
          window.viewerGoHeading=function(id){const h=src.querySelector('[data-hid="'+id+'"]');if(h)h.scrollIntoView({block:'start'});return !!h;};
          window.viewerEdits=function(){let out={};for(const p of src.querySelectorAll('[data-k]')){if(p.dataset.orig===undefined)continue;let t=p.innerText;if(t!==p.dataset.orig)out[p.dataset.k]=t;}return JSON.stringify(out);};
          window.addEventListener('resize',()=>{if(mode==='single')fitSingle();else if(mode==='grid')gridZoom();});
          window.viewerCount=0;window.viewerLimit=false;
        })();
        """;
        String viewport=paged?"width="+(int)Math.ceil(pageWidth+16):"width=device-width,initial-scale=1";
        css=css.replace("content:'쪽 구분'","content:'"+L.t("쪽 구분").replace("'","")+"'");
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='"+viewport+"'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src file:; script-src 'nonce-viewer131'\"><style>"+css+"</style></head><body><main id='source'>"+body+"</main><main id='pages'></main><script nonce='viewer131'>"+script+"viewerRebuild("+paged+","+(zoom/100.0)+","+line+","+(!tableFit)+");"+(single&&paged?"viewerMode('single');":"")+"</script></body></html>";
    }

    static String jsString(String s){StringBuilder b=new StringBuilder("'");for(char c:s.toCharArray()){if(c=='\''||c=='\\')b.append('\\').append(c);else if(c<32||c>126)b.append(String.format(Locale.US,"\\u%04x",(int)c));else b.append(c);}return b.append('\'').toString();}
}
