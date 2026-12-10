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
    /** fit: 0 너비 맞춤, 1 쪽 전체 맞춤, 2 실제 크기(100%) */
    static String html(String body,int zoom,float line,int tone,boolean paged,boolean tableFit,boolean single,int fit){
        boolean dark=tone==3;
        String color=tone==3?"#e5e5ea":tone==1?"#4b3b2a":"#1c1c1e";
        String bg=tone==3?"#1c1c1e":tone==1?"#f4ecd8":tone==2?"#ececec":"#fff";
        String desk=tone==3?"#000":tone==1?"#e3d7bf":tone==2?"#cfcfd4":"#e9e9ee";
        double pageWidth=794;Matcher m=WIDTH.matcher(body.length()>4000?body.substring(0,4000):body);if(m.find())try{pageWidth=Double.parseDouble(m.group(1));}catch(Exception ignored){}
        String css=":root{--scale:"+(zoom/100.0)+";--line:"+line+";--paper:"+bg+";--ink:"+color+";--desk:"+desk+";--accent:"+(dark?"#0a84ff":"#0064e0")+";}"+
        """
        @font-face{font-family:'HwpSerif';src:url('fonts/NanumMyeongjo-Regular.ttf');font-weight:400}
        @font-face{font-family:'HwpSerif';src:url('fonts/NanumMyeongjo-Bold.ttf');font-weight:700}
        :root{--pw:794px;--ph:1123px;--pt:50px;--pb:55px;--pl:54px;--pr:54px;--ht:25px;--hh:20px;--fb:20px;--fh:25px;--gz:.3;--fit:1}
        *{box-sizing:border-box}html,body{margin:0;padding:0}body{font-family:sans-serif;color:var(--ink);background:var(--paper);font-size:calc(12pt * var(--scale));line-height:var(--line);word-break:keep-all;overflow-wrap:break-word;hyphens:none;-webkit-text-size-adjust:100%;tab-size:4}
        #source{padding:18px}body.paged{background:var(--desk)}body.paged #source{display:none}#pages{display:none}body.paged #pages{display:block;padding:8px 0}
        .sheet{width:var(--pw);height:var(--ph);margin:0 auto 12px;position:relative;background:var(--paper);padding:var(--pt) var(--pr) var(--pb) var(--pl);box-shadow:0 1px 3px #0000001a,0 6px 20px #0000000f;zoom:var(--fit,1)}
        .paper{height:calc(var(--ph) - var(--pt) - var(--pb));display:flow-root;overflow:hidden}.folio{position:absolute;bottom:calc(var(--fb) * .6);left:0;right:0;text-align:center;font:12px sans-serif;color:#8e8e93}
        body.nofolio .folio{display:none}
        .hdr,.ftr{position:absolute;left:var(--pl);right:var(--pr);overflow:hidden}.hdr{top:var(--ht);height:var(--hh)}.ftr{bottom:var(--fb);height:var(--fh);display:flex;flex-direction:column;justify-content:flex-end}
        .p{min-height:1em;margin:0 0 .35em;white-space:pre-wrap;word-break:keep-all;overflow-wrap:break-word}.plain{white-space:pre-wrap;tab-size:4}.p:empty:before{content:' ';white-space:pre}
        .hp{min-height:0}.hp:empty:before{content:'\\200b'}
        .ln{display:block;white-space:pre;text-indent:0;min-height:1px}.ln.first{text-indent:inherit}.ln:empty:before{content:'\\200b'}.hp.j .ln:not(.last),.hp.jd .ln{text-align-last:justify}.pagebreak.lb{display:none}
        body:not(.paged) .ln,body.editing .ln{display:inline;white-space:pre-wrap;line-height:inherit!important;transform:none!important;width:auto!important}
        table{border-collapse:collapse;max-width:100%;width:100%;table-layout:fixed;margin:5px 0 8px;white-space:normal}
        td,th{border:1px solid #9a9aa0;padding:5px;vertical-align:top;min-width:0;overflow-wrap:break-word;word-break:keep-all}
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
          let sheet,paper,count=0,limit=false,overflow=false,mode='scroll',cur=0,wasPaged=false,fit=0;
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
          function tryPlace(n){paper.appendChild(n);if(fits())return true;n.remove();return false;}
          function place(n){if(limit||overflow||!n)return;if(tryPlace(n))return;
            if(n.nodeType!==1){if(!empty()&&!newPage())return;if(!tryPlace(n))shrink(n);return;}
            let t=tableOnly(n);if(t&&t.rows.length){splitTable(t);return;}
            if(n.querySelector('table,.pagebreak')){const parts=fragments(n);if(parts.length>1){for(const p of parts){if(limit||overflow)return;if(p===null){if(!empty()&&!newPage())return;}else place(p);}return;}}
            if(n.textContent.length<=260&&!empty()){if(!newPage())return;if(tryPlace(n))return;}
            if(!n.querySelector('table,img,.shape,.noimg')&&n.textContent.length){splitText(n);return;}
            if(!empty()){if(!newPage())return;if(tryPlace(n))return;}shrink(n);
          }
          // 축소는 실제 표시 높이로 재측정하며, 실패 시 원문 읽기 보기로 넘긴다.
          function shrink(n){let box=document.createElement('div');box.appendChild(n);paper.appendChild(box);let z=1;
            for(let i=0;i<16&&!fits();i++){const pr=paper.getBoundingClientRect(),br=box.getBoundingClientRect(),available=pr.bottom-br.top,rendered=br.height;if(!Number.isFinite(available)||!Number.isFinite(rendered)||available<=0||rendered<=0)break;let next=z*Math.min(.97,available/rendered*.97);if(!Number.isFinite(next)||next<=0||next>=z)break;z=next;box.style.zoom=String(z);}if(!fits())overflow=true;
          }
          // 텍스트와 빈 줄·줄바꿈·그림 같은 원자 노드를 함께 세어 내용이나 서식이 사라지지 않게 한다.
          function unitTree(n){let kids=n.nodeType===1&&!['TABLE','IMG','BR','HR','SVG','CANVAS','VIDEO','OBJECT','IFRAME'].includes(n.tagName)?Array.from(n.childNodes).map(unitTree):[];let size=n.nodeType===3?n.length:kids.length?kids.reduce((a,k)=>a+k.size,0):1;if(n.nodeType===1&&['TD','TH'].includes(n.tagName)&&!kids.length)size=0;else if(n.nodeType===1&&size===0){kids=[];size=1;}return {n,kids,size};}
          function sliceUnits(t,a,b){if(a>=b||a>=t.size||b<=0)return null;if(a<=0&&b>=t.size)return t.n.cloneNode(true);if(t.n.nodeType===3)return document.createTextNode(t.n.data.slice(Math.max(0,a),Math.min(t.size,b)));if(!t.kids.length)return t.n.cloneNode(true);let n=t.n.cloneNode(false),at=0;for(const k of t.kids){const c=sliceUnits(k,a-at,b-at);if(c)n.appendChild(c);at+=k.size;if(at>=b)break;}return n;}
          function safeCut(t,k){if(k<=0||k>=t.size)return k;if(t.n.nodeType===3){const a=t.n.data.charCodeAt(k-1),b=t.n.data.charCodeAt(k);return a>=55296&&a<=56319&&b>=56320&&b<=57343?k-1:k;}let at=0;for(const c of t.kids){if(k<at+c.size)return at+safeCut(c,k-at);at+=c.size;}return k;}
          function lineCuts(t){let out=[];function walk(x,at){if(x.n.nodeType===1&&x.n.classList.contains('ln')){out.push(at+x.size);return;}for(const c of x.kids){walk(c,at);at+=c.size;}}walk(t,0);return out;}
          function piece(t,a,b){let n=sliceUnits(t,a,b);if(a>0){n.style.textIndent='0';n.style.marginTop='0';}if(b<t.size)n.style.marginBottom='0';return n;}
          function splitText(n){const t=unitTree(n),total=t.size,cuts=lineCuts(t);let at=0;
            function bestFit(values){let lo=0,hi=values.length-1,best=at;while(lo<=hi){const mid=Math.floor((lo+hi)/2),end=values[mid],test=piece(t,at,end);paper.appendChild(test);const ok=fits();test.remove();if(ok){best=end;lo=mid+1;}else hi=mid-1;}return best;}
            while(at<total&&!limit&&!overflow){let best=at;const ends=cuts.filter(k=>k>at);if(ends.length){if(ends[ends.length-1]!==total)ends.push(total);best=bestFit(ends);if(best===at&&!empty()){if(!newPage())return;continue;}}
              if(best===at){let lo=at+1,hi=total;while(lo<=hi){const mid=Math.floor((lo+hi)/2),test=piece(t,at,mid);paper.appendChild(test);const ok=fits();test.remove();if(ok){best=mid;lo=mid+1;}else hi=mid-1;}}
              best=safeCut(t,best);if(best<=at){if(!empty()){if(!newPage())return;continue;}shrink(piece(t,at,total));return;}
              let chunk=piece(t,at,best);if(best<total&&chunk.textContent.length<8&&!empty()){if(!newPage())return;continue;}
              if(!tryPlace(chunk)){if(!empty()){if(!newPage())return;continue;}shrink(piece(t,at,total));return;}at=best;
            }
          }
          function rowPart(t,rows){const part=t.cloneNode(false);for(const c of t.children)if(c.tagName==='COLGROUP')part.appendChild(c.cloneNode(true));const b=document.createElement('tbody');part.appendChild(b);for(const r of rows)b.appendChild(r);return part;}
          // 원본 행의 높이 지정은 유지하되, 실제로 이어 나누는 행의 최소 높이만 해제한다.
          function cutRow(row,trees,budget,total,prefer){const head=row.cloneNode(false),tail=row.cloneNode(false);head.style.removeProperty('height');tail.style.removeProperty('height');let used=0;
            for(const t of trees){let k=safeCut(t,Math.floor(budget*t.size/total));if(prefer&&k>0&&k<t.size){const ends=lineCuts(t).filter(x=>x<=k);if(ends.length)k=ends[ends.length-1];}used+=k;let a=sliceUnits(t,0,k)||t.n.cloneNode(false),b=sliceUnits(t,k,t.size)||t.n.cloneNode(false);a.style.removeProperty('height');b.style.removeProperty('height');head.appendChild(a);tail.appendChild(b);}return {head,tail,used};}
          function splitRow(t,row){if(Array.from(row.cells).some(c=>c.rowSpan!==1))return null;const trees=Array.from(row.cells).map(unitTree),total=trees.reduce((a,c)=>a+c.size,0);if(!total)return null;
            // 높이 정보만 과다한 행은 글을 억지로 쪼개지 않는다.
            const full=cutRow(row,trees,total,total,false),whole=rowPart(t,[full.head]);if(tryPlace(whole))return {tail:null};
            for(const prefer of [true,false]){let lo=1,hi=total-1,best=null;while(lo<=hi){const mid=Math.floor((lo+hi)/2),parts=cutRow(row,trees,mid,total,prefer);if(!parts.used){lo=mid+1;continue;}const test=rowPart(t,[parts.head]);paper.appendChild(test);const ok=fits();test.remove();if(ok){best=parts;lo=mid+1;}else hi=mid-1;}if(best&&best.used>0&&best.used<total&&(empty()||best.used>=8)&&Array.from(best.tail.cells).reduce((a,c)=>a+unitTree(c).size,0)<total&&tryPlace(rowPart(t,[best.head])))return {tail:best.tail};}return null;
          }
          function splitTable(t){const rows=Array.from(t.rows);let groups=[],start=0,end=0;
            for(let i=0;i<rows.length;i++){end=Math.max(end,i);for(const c of rows[i].cells)end=Math.max(end,c.rowSpan===0?rows.length-1:i+Math.max(1,c.rowSpan)-1);if(i>=end||i===rows.length-1){groups.push(rows.slice(start,i+1));start=i+1;}}
            let part=null,body=null,i=0;function stop(){part=null;body=null;}
            function tableStart(){part=rowPart(t,[]);body=part.tBodies[0];paper.appendChild(part);}
            while(i<groups.length&&!limit&&!overflow){if(!part)tableStart();const group=groups[i],added=group.map(r=>r.cloneNode(true));added.forEach(r=>body.appendChild(r));if(fits()){i++;continue;}const oversized=added.length===1&&added[0].getBoundingClientRect().height>paper.getBoundingClientRect().height-2;added.forEach(r=>r.remove());if(!body.rows.length)part.remove();stop();
              if(group.length===1&&(oversized||empty())){const result=splitRow(t,group[0]);if(result){if(result.tail){groups[i]=[result.tail];}else{i++;}continue;}}
              if(!empty()){if(!newPage())return;continue;}
              // 병합 행 묶음이나 분할 불가 개체는 원형을 유지하고 축소한다.
              shrink(rowPart(t,added));i++;
            }
          }
          // 종이 안쪽 폭(px). 용지보다 넓은 표를 이 폭에 맞춰 줄일 때 쓴다.
          function availWidth(){const cs=getComputedStyle(root);const l=parseFloat(cs.getPropertyValue('--pl'))||0,r=parseFloat(cs.getPropertyValue('--pr'))||0;return Math.max(80,pw-l-r);}
          // 표 폭을 비율(colgroup)로 바꿔 용지 폭을 넘지 않게 한다. 용지에 들어가는 표는 그대로 둔다.
          function normalizeTable(t){let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,Math.min(100,cell.rowSpan)),raw=cell.getAttribute('data-orig-width')||cell.style.width;if(raw){cell.setAttribute('data-orig-width',raw);let w=parseFloat(raw);if(w>0)for(let j=i;j<i+cs;j++)widths[j]=Math.max(widths[j]||0,w/cs);}for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);}active=active.map(x=>Math.max(0,(x||0)-1));}if(max>100||!max)return;
            const known=widths.filter(x=>x>0),declared=parseFloat(t.style.width)||0;
            const total=declared>0?declared:(known.length?known.reduce((a,b)=>a+b,0)*4/3:0);
            const wide=total>availWidth()+1;
            if(t.classList.contains('ht')&&!wide)return;
            if(wide){t.style.width='100%';t.style.maxWidth='100%';t.style.tableLayout='fixed';}
            const fallback=known.length?known.reduce((a,b)=>a+b,0)/known.length:1,ws=Array.from({length:max},(_,i)=>widths[i]||fallback),sum=ws.reduce((a,b)=>a+b,0)||1;
            for(const row of t.rows)for(const cell of row.cells)cell.style.width='';
            for(const col of Array.from(t.children))if(col.tagName==='COLGROUP')col.remove();let cg=document.createElement('colgroup');for(const w of ws){let col=document.createElement('col');col.style.width=(w/sum*100)+'%';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          function htCols(t){if(t.dataset.cols)return;t.dataset.cols='1';let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,cell.rowSpan);if(cs===1&&cell.style.width)widths[i]=parseFloat(cell.style.width);for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);}active=active.map(x=>Math.max(0,(x||0)-1));}if(max>100||!max||widths.filter(x=>x>0).length<max)return;let cg=document.createElement('colgroup');for(let i=0;i<max;i++){let col=document.createElement('col');col.style.width=widths[i]+'pt';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          function fitLines(){const ls=Array.from(dest.querySelectorAll('.ln'));const m=ls.map(l=>[l.scrollWidth,l.clientWidth]);ls.forEach((l,i)=>{const [sw,cw]=m[i];if(cw>0&&sw>cw+1){const r=Math.max(.6,cw/sw);l.style.transformOrigin='0 0';l.style.transform='scaleX('+r.toFixed(4)+')';l.style.width=(100/r).toFixed(3)+'%';}});}
          // scrollHeight는 내용이 적어도 clientHeight 이상이므로 실제 배치된 끝 위치를 측정한다.
          // 짧은 1~3쪽 공고문은 표지·여백 때문에 쪽이 비어 보여도 쪽 나눔이 맞는 경우가 많다.
          function audit(){const pages=dest.children.length;if(pages<4)return false;let thin=0;for(let i=0;i<pages-1;i++){const p=dest.children[i].querySelector('.paper');if(!p||!p.clientHeight)continue;const r=p.getBoundingClientRect();let bottom=r.top;for(const n of p.childNodes){if(n.nodeType===1)bottom=Math.max(bottom,n.getBoundingClientRect().bottom);else if(n.nodeType===3&&n.textContent.trim()){const range=document.createRange();range.selectNode(n);bottom=Math.max(bottom,range.getBoundingClientRect().bottom);}}if(bottom-r.top<r.height*.3)thin++;}return thin>=2&&thin/(pages-1)>=.5;}
          // 화면 맞춤: 한 쪽씩 보기는 늘 쪽 전체, 그 밖에는 고른 맞춤(0 너비·1 쪽 전체·2 실제 크기)을 따른다.
          function applyFit(){let z=1;const w=Math.max(120,window.innerWidth-8),h=Math.max(120,window.innerHeight-8);
            if(mode==='single')z=Math.min(1,w/pw,h/ph);
            else if(mode==='scroll'){if(fit===0)z=w/pw;else if(fit===1)z=Math.min(w/pw,h/ph);}
            if(!isFinite(z)||z<=0)z=1;z=Math.max(.05,Math.min(3,z));const v=z.toFixed(4);root.style.setProperty('--fit',v);
            if(mode==='grid')return;for(const s of dest.children)s.style.zoom=v;}
          function fitSingle(){applyFit();}
          function gridZoom(){let w=window.innerWidth-16;let cols=w>1000?5:w>760?4:3;root.style.setProperty('--gz',String(Math.max(.08,(w-14*(cols+1))/cols/pw)));}
          function show(i){cur=Math.max(0,Math.min(Math.max(0,count-1),i));for(let k=0;k<dest.children.length;k++){dest.children[k].classList.toggle('cur',k===cur);if(mode!=='single')dest.children[k].style.zoom='';}
            if(mode==='single'){fitSingle();window.scrollTo(0,0);}else if(mode==='grid'){gridZoom();let t=dest.children[cur];if(t)t.scrollIntoView({block:'center'});}else{applyFit();let t=dest.children[cur];if(t)t.scrollIntoView({block:'start'});}}
          function rebuild(paged,scale,line,wide,fitMode){if(typeof fitMode==='number'&&isFinite(fitMode))fit=Math.max(0,Math.min(2,Math.round(fitMode)));root.style.setProperty('--scale',String(scale));root.style.setProperty('--line',String(line));root.style.setProperty('--fit','1');const b=document.body;b.classList.remove('single','grid');b.classList.toggle('wide',wide);b.classList.toggle('paged',paged);dest.replaceChildren();count=0;limit=false;overflow=false;window.viewerThin=false;
            for(const t of src.querySelectorAll('table.ht'))htCols(t);if(paged||!wide)for(const t of src.querySelectorAll('table'))normalizeTable(t);
            if(paged){newPage();for(const n of Array.from(src.childNodes)){for(const node of fragments(n)){if(limit||overflow)break;if(node===null){if(!empty())newPage();}else if(node.nodeType===1||node.textContent.trim())place(node);}if(limit||overflow)break;}
              if(!limit&&!overflow){if(count>1&&empty()){sheet.remove();count--;}fitLines();for(const sh of dest.children){const p=sh.querySelector('.paper');if(p&&p.scrollHeight>p.clientHeight+2){overflow=true;break;}}if(!overflow)window.viewerThin=audit();}
              if(limit||overflow){b.classList.remove('paged');dest.replaceChildren();count=0;window.viewerThin=overflow;}else{b.classList.toggle('single',mode==='single');b.classList.toggle('grid',mode==='grid');}}
            window.viewerCount=count;window.viewerLimit=limit;if(count)show(Math.min(cur,count-1));return count;}
          window.viewerRebuild=rebuild;
          window.viewerGo=function(i){show(i);return cur;};
          window.viewerMode=function(m){mode=m;const b=document.body,paged=b.classList.contains('paged');b.classList.toggle('single',paged&&m==='single');b.classList.toggle('grid',paged&&m==='grid');if(count)show(cur);else applyFit();return cur;};
          window.viewerFit=function(f){fit=Math.max(0,Math.min(2,Math.round(Number(f)||0)));applyFit();return fit;};
          window.viewerCurrent=function(){if(!count)return 0;if(mode==='single')return cur+1;let y=Math.min(window.innerHeight/3,200),n=0;for(let k=0;k<dest.children.length;k++){if(dest.children[k].getBoundingClientRect().top<=y)n=k;else break;}cur=n;return n+1;};
          window.viewerEdit=function(on){const b=document.body;if(on){wasPaged=b.classList.contains('paged');b.classList.remove('paged','single','grid');b.classList.add('editing');for(const l of src.querySelectorAll('.ln')){l.replaceWith(...l.childNodes);}for(const b of src.querySelectorAll('.pagebreak.lb'))b.remove();for(const p of src.querySelectorAll('[data-k]')){p.contentEditable='true';p.spellcheck=false;if(p.dataset.orig===undefined)p.dataset.orig=p.innerText;}}
            else{b.classList.remove('editing');for(const p of src.querySelectorAll('[data-k]'))p.contentEditable='false';if(wasPaged)b.classList.add('paged');if(mode!=='scroll')window.viewerMode(mode);}return true;};
          window.viewerToc=function(){let out=[],seen=new Set();const scan=(root,page)=>{for(const h of root.querySelectorAll('[data-h]')){const id=h.dataset.hid;if(seen.has(id))continue;seen.add(id);let t=(h.innerText||h.textContent||'').replace(/\s+/g,' ').trim();if(!t)continue;out.push({t:t.slice(0,80),l:parseInt(h.dataset.h)||1,p:page,id:id});}};
            if(document.body.classList.contains('paged')&&count){for(let k=0;k<dest.children.length;k++)scan(dest.children[k],k);}else scan(src,-1);return JSON.stringify(out.slice(0,400));};
          window.viewerGoHeading=function(id){const h=src.querySelector('[data-hid="'+id+'"]');if(h)h.scrollIntoView({block:'start'});return !!h;};
          window.viewerEdits=function(){let out={};for(const p of src.querySelectorAll('[data-k]')){if(p.dataset.orig===undefined)continue;let t=p.innerText;if(t!==p.dataset.orig)out[p.dataset.k]=t;}return JSON.stringify(out);};
          window.addEventListener('resize',()=>{if(mode==='single')fitSingle();else if(mode==='grid')gridZoom();else applyFit();});
          window.viewerCount=0;window.viewerLimit=false;window.viewerThin=false;
        })();
        """;
        String viewport="width=device-width,initial-scale=1";
        css=css.replace("content:'쪽 구분'","content:'"+L.t("쪽 구분").replace("'","")+"'");
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='"+viewport+"'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; font-src file:; script-src 'nonce-viewer131'\"><style>"+css+"</style></head><body><main id='source'>"+body+"</main><main id='pages'></main><script nonce='viewer131'>"+script+"viewerRebuild("+paged+","+(zoom/100.0)+","+line+","+(!tableFit)+");"+(single&&paged?"viewerMode('single');":"")+"viewerFit("+fit+");"+"</script></body></html>";
    }

    static String jsString(String s){StringBuilder b=new StringBuilder("'");for(char c:s.toCharArray()){if(c=='\''||c=='\\')b.append('\\').append(c);else if(c<32||c>126)b.append(String.format(Locale.US,"\\u%04x",(int)c));else b.append(c);}return b.append('\'').toString();}
}
