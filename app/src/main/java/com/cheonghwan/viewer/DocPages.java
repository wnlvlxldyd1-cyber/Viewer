package com.cheonghwan.viewer;

final class DocPages {
    static String html(String body,int zoom,float line,boolean dark,boolean paged,boolean tableFit){
        String color=dark?"#e5e5ea":"#1c1c1e";
        String bg=dark?"#1c1c1e":"#fff";
        String css=":root{--scale:"+(zoom/100.0)+";--line:"+line+";--paper:"+bg+";--ink:"+color+";--desk:"+(dark?"#000":"#e9e9ee")+";}"+
        """
        *{box-sizing:border-box}html,body{margin:0;padding:0}body{font-family:sans-serif;color:var(--ink);background:var(--paper);font-size:calc(12pt * var(--scale));line-height:var(--line);overflow-wrap:anywhere;-webkit-text-size-adjust:100%}
        #source{padding:18px}body.paged{background:var(--desk)}body.paged #source{display:none}#pages{display:none}body.paged #pages{display:block}
        .sheet{width:794px;height:1123px;margin:0 auto 12px;position:relative;background:var(--paper);padding:50px 54px 55px;box-shadow:0 1px 3px #0000001a,0 6px 20px #0000000f}
        .paper{height:1018px;display:flow-root;overflow:hidden}.folio{position:absolute;bottom:19px;left:0;right:0;text-align:center;font:12px sans-serif;color:#8e8e93}
        .p{min-height:1em;margin:0 0 .35em;white-space:pre-wrap;overflow-wrap:anywhere}.plain{white-space:pre-wrap;tab-size:4}.p:empty:before{content:' ';white-space:pre}
        table{border-collapse:collapse;max-width:100%;width:100%;table-layout:fixed;margin:5px 0 8px;white-space:normal}
        td,th{border:1px solid #9a9aa0;padding:5px;vertical-align:top;min-width:0;overflow-wrap:anywhere;word-break:normal}
        td .p,th .p{margin:0;min-height:0;white-space:pre-wrap}td table{margin:0}img{max-width:100%;height:auto}
        body.wide table{table-layout:auto;width:max-content;max-width:none}body.wide td,body.wide th{min-width:40px}
        .sheet table{max-width:100%;width:100%;table-layout:fixed}.sheet td,.sheet th{min-width:0}
        pre{white-space:pre-wrap;padding:10px;background:#8e8e931a;border-radius:5px}code{font-family:monospace}blockquote{border-left:3px solid #c7c7cc;padding-left:12px;margin-left:0}h1,h2,h3{line-height:1.3;margin:.5em 0}a{color:#0064e0}
        .pagebreak{margin:18px 0;padding:8px;text-align:center;border-block:1px solid #c7c7cc;color:#8e8e93;font:12px sans-serif}.pagebreak:after{content:'쪽 구분'}
        .sheet .pagebreak{display:none}p{margin:.4em 0}
        @media print{@page{size:A4;margin:0}html,body{background:#fff!important;color:#111!important;margin:0!important;padding:0!important}body.paged #pages{display:block}.sheet{width:210mm;height:297mm;margin:0;padding:50px 54px 55px;box-shadow:none;background:#fff!important;color:#111!important;break-after:page;page-break-after:always}.sheet:last-child{break-after:auto;page-break-after:auto}.paper{overflow:hidden}.folio{color:#666}body:not(.paged) #source{padding:15mm}.pagebreak{break-before:page;page-break-before:always}tr{break-inside:avoid;page-break-inside:avoid}thead{display:table-header-group}table{max-width:100%;width:100%;table-layout:fixed}td,th{min-width:0}body.wide table{width:100%;max-width:100%;table-layout:fixed}}
        """;
        if(dark)css+="@media screen{span,div.p{color:inherit!important}}";
        String script="""
        (function(){
          const src=document.getElementById('source'), dest=document.getElementById('pages');
          let sheet,paper,count=0,limit=false;
          function newPage(){if(count>=500){limit=true;return false;}sheet=document.createElement('section');sheet.className='sheet';paper=document.createElement('div');paper.className='paper';sheet.appendChild(paper);let f=document.createElement('div');f.className='folio';f.textContent=String(++count);sheet.appendChild(f);dest.appendChild(sheet);return true;}
          function fits(){return paper.scrollHeight<=paper.clientHeight+2;}
          function empty(){return !paper.firstChild;}
          function wrapClone(n,fragment){let clone=n.cloneNode(false);clone.appendChild(fragment);return clone;}
          function fragments(n){if(n.nodeType!==1)return [n.cloneNode(true)];if(n.classList.contains('pagebreak'))return [null];let markers=Array.from(n.querySelectorAll('.pagebreak,table')).filter(m=>!m.parentElement.closest('table'));if(!markers.length)return [n.cloneNode(true)];let out=[],prev=null;for(const m of markers){let r=document.createRange();r.selectNodeContents(n);if(prev)r.setStartAfter(prev);r.setEndBefore(m);if(!r.collapsed)out.push(wrapClone(n,r.cloneContents()));out.push(m.classList.contains('pagebreak')?null:m.cloneNode(true));prev=m;}let r=document.createRange();r.selectNodeContents(n);r.setStartAfter(prev);if(!r.collapsed)out.push(wrapClone(n,r.cloneContents()));return out;}
          function tableOnly(n){if(n.nodeType!==1)return null;if(n.tagName==='TABLE')return n;let ts=n.querySelectorAll('table');if(ts.length===1&&n.textContent.trim()===ts[0].textContent.trim())return ts[0];return null;}
          function place(n){if(limit||!n)return;paper.appendChild(n);if(fits())return;n.remove();if(!empty()){if(!newPage())return;paper.appendChild(n);if(fits())return;n.remove();}
            let t=tableOnly(n);if(t&&t.rows.length>1){splitTable(t);return;}if(n.nodeType===1&&!n.querySelector('table,img')&&n.textContent.length>80){splitText(n);return;}shrink(n);
          }
          function shrink(n){let box=document.createElement('div');box.appendChild(n);paper.appendChild(box);if(!fits()){let available=paper.clientHeight-(box.offsetTop-paper.offsetTop);let natural=box.scrollHeight;let ratio=Math.min(1,Math.max(0.03,available/Math.max(1,natural))*0.985);box.style.zoom=String(ratio);if(!fits())box.style.zoom=String(ratio*0.96);} }
          function splitTable(t){
            const rows=Array.from(t.rows);let groups=[],start=0,end=0;
            for(let i=0;i<rows.length;i++){end=Math.max(end,i);for(const c of rows[i].cells)end=Math.max(end,i+Math.max(1,c.rowSpan)-1);if(i>=end||i===rows.length-1){groups.push(rows.slice(start,i+1));start=i+1;}}
            let part=null,body=null;
            function tableStart(){part=t.cloneNode(false);for(const child of t.children)if(child.tagName==='COLGROUP')part.appendChild(child.cloneNode(true));body=document.createElement('tbody');part.appendChild(body);paper.appendChild(part);}
            for(const group of groups){if(limit)return;if(!part)tableStart();const added=group.map(r=>r.cloneNode(true));added.forEach(r=>body.appendChild(r));if(fits())continue;added.forEach(r=>r.remove());if(!body.rows.length)part.remove();if(!empty()&&!newPage())return;tableStart();added.forEach(r=>body.appendChild(r));if(!fits()){part.remove();shrink(part);part=null;body=null;if(!newPage())return;}}
          }
          function textPoint(n,k){let w=document.createTreeWalker(n,NodeFilter.SHOW_TEXT);let x;while((x=w.nextNode())){if(k<=x.length)return [x,k];k-=x.length;}return [n,n.childNodes.length];}
          function piece(n,start,end){let a=textPoint(n,start),b=textPoint(n,end);let r=document.createRange();r.setStart(a[0],a[1]);r.setEnd(b[0],b[1]);return wrapClone(n,r.cloneContents());}
          function splitText(n){let total=n.textContent.length,at=0;while(at<total&&!limit){let lo=at+1,hi=total,best=at;while(lo<=hi){let mid=Math.floor((lo+hi)/2),test=piece(n,at,mid);paper.appendChild(test);let ok=fits();test.remove();if(ok){best=mid;lo=mid+1;}else hi=mid-1;}if(best===at){if(!empty()){if(!newPage())return;continue;}shrink(piece(n,at,total));return;}if(best<total&&best-at>30){let segment=n.textContent.slice(at,best);let space=segment.lastIndexOf(' ');if(space>segment.length*0.8)best=at+space+1;const code=n.textContent.charCodeAt(best-1);if(code>=55296&&code<=56319)best--; }paper.appendChild(piece(n,at,best));at=best;if(at<total&&!newPage())return;}}
          function normalizeTable(t){let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,cell.rowSpan),raw=cell.getAttribute('data-orig-width')||cell.style.width;if(raw){cell.setAttribute('data-orig-width',raw);let w=parseFloat(raw);if(w>0)for(let j=i;j<i+cs;j++)widths[j]=Math.max(widths[j]||0,w/cs);}for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);cell.style.width='';}active=active.map(x=>Math.max(0,(x||0)-1));}if(max>100||!max)return;let known=widths.filter(x=>x>0),fallback=known.length?known.reduce((a,b)=>a+b,0)/known.length:1,ws=Array.from({length:max},(_,i)=>widths[i]||fallback),sum=ws.reduce((a,b)=>a+b,0);for(const col of Array.from(t.children))if(col.tagName==='COLGROUP')col.remove();let cg=document.createElement('colgroup');for(const w of ws){let col=document.createElement('col');col.style.width=(w/sum*100)+'%';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          function rebuild(paged,scale,line,wide){document.documentElement.style.setProperty('--scale',String(scale));document.documentElement.style.setProperty('--line',String(line));document.body.classList.toggle('wide',wide);document.body.classList.toggle('paged',paged);dest.replaceChildren();count=0;limit=false;if(paged||!wide)for(const t of src.querySelectorAll('table'))normalizeTable(t);if(paged){newPage();for(const n of Array.from(src.childNodes)){for(const node of fragments(n)){if(limit)break;if(node===null){if(!empty())newPage();}else if(node.nodeType===1||node.textContent.trim())place(node);}if(limit)break;}if(limit){document.body.classList.remove('paged');dest.replaceChildren();count=0;}else if(count>1&&empty()){sheet.remove();count--;}}window.viewerCount=count;window.viewerLimit=limit;return count;}
          window.viewerRebuild=rebuild;window.viewerGo=function(i){let target=dest.children[Math.max(0,Math.min(count-1,i))];if(target)target.scrollIntoView({block:'start'});};window.viewerCurrent=function(){if(!count)return 0;let y=window.scrollY+Math.min(window.innerHeight/3,200);return Math.max(1,Math.min(count,Math.floor(y/1135)+1));};
          window.viewerCount=0;window.viewerLimit=false;
        })();
        """;
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width="+(paged?"794":"device-width")+(paged?"":",initial-scale=1")+"'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; script-src 'nonce-viewer120'\"><style>"+css+"</style></head><body><main id='source'>"+body+"</main><main id='pages'></main><script nonce='viewer120'>"+script+"viewerRebuild("+paged+","+(zoom/100.0)+","+line+","+(!tableFit)+");</script></body></html>";
    }
}
