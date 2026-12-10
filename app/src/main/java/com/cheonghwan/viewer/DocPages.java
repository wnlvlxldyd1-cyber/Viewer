package com.cheonghwan.viewer;

final class DocPages {
    static String html(String body,int zoom,float line,boolean dark,boolean paged,boolean tableFit){
        String color=dark?"#e6efed":"#172b2a";
        String bg=dark?"#1c2525":"#fff";
        String css=":root{--scale:"+(zoom/100.0)+";--line:"+line+";--paper:"+bg+";--ink:"+color+";}"+
        """
        *{box-sizing:border-box}html,body{margin:0;padding:0}body{font-family:sans-serif;color:var(--ink);background:var(--paper);font-size:calc(12pt * var(--scale));line-height:var(--line);overflow-wrap:anywhere;-webkit-text-size-adjust:100%}
        #source{padding:18px}body.paged{background:#dce4e3}body.paged #source{display:none}#pages{display:none}body.paged #pages{display:block}
        .sheet{width:794px;height:1123px;margin:0 auto 12px;position:relative;background:var(--paper);padding:50px 54px 55px;box-shadow:0 1px 5px #0002}
        .paper{height:1018px;display:flow-root;overflow:hidden}.folio{position:absolute;bottom:19px;left:0;right:0;text-align:center;font:12px sans-serif;color:#7e9290}
        .p{min-height:1em;margin:0 0 .35em;white-space:pre-wrap;overflow-wrap:anywhere}.plain{white-space:pre-wrap;tab-size:4}.p:empty:before{content:' ';white-space:pre}
        table{border-collapse:collapse;max-width:100%;width:100%;table-layout:fixed;margin:5px 0 8px;white-space:normal}
        td,th{border:1px solid #859693;padding:5px;vertical-align:top;min-width:0;overflow-wrap:anywhere;word-break:normal}
        td .p,th .p{margin:0;min-height:0;white-space:pre-wrap}td table{margin:0}img{max-width:100%;height:auto}
        body.wide table{table-layout:auto;width:max-content;max-width:none}body.wide td,body.wide th{min-width:40px}
        .sheet table{max-width:100%;width:100%;table-layout:fixed}.sheet td,.sheet th{min-width:0}
        pre{white-space:pre-wrap;padding:10px;background:#8a98951a;border-radius:5px}code{font-family:monospace}blockquote{border-left:3px solid #719993;padding-left:12px;margin-left:0}h1,h2,h3{line-height:1.3;margin:.5em 0}a{color:#448d89}
        .pagebreak{margin:18px 0;padding:8px;text-align:center;border-block:1px solid #9aafab;color:#78908e;font:12px sans-serif}.pagebreak:after{content:'쪽 구분'}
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
          function len(n){return n.nodeType===1?n.textContent.length:0;}
          function wrapClone(n,fragment){let clone=n.cloneNode(false);clone.appendChild(fragment);return clone;}
          function fragments(n){if(n.nodeType!==1)return [n.cloneNode(true)];if(n.classList.contains('pagebreak'))return [null];let markers=Array.from(n.querySelectorAll('.pagebreak,table')).filter(m=>!m.parentElement.closest('table'));if(!markers.length)return [n.cloneNode(true)];let out=[],prev=null;for(const m of markers){let r=document.createRange();r.selectNodeContents(n);if(prev)r.setStartAfter(prev);r.setEndBefore(m);if(!r.collapsed)out.push(wrapClone(n,r.cloneContents()));out.push(m.classList.contains('pagebreak')?null:m.cloneNode(true));prev=m;}let r=document.createRange();r.selectNodeContents(n);r.setStartAfter(prev);if(!r.collapsed)out.push(wrapClone(n,r.cloneContents()));return out;}
          function tableOnly(n){if(n.nodeType!==1)return null;if(n.tagName==='TABLE')return n;let ts=n.querySelectorAll('table');if(ts.length===1&&n.textContent.trim()===ts[0].textContent.trim())return ts[0];return null;}
          function tryPlace(n){if(!n)return false;paper.appendChild(n);if(fits())return true;n.remove();return false;}
          // 쪽은 다음 내용이 정말 자리에 들어가지 않을 때만 넘긴다. 그래서 한 줄만 있는 쪽이 생기지 않는다.
          function place(n){
            if(limit||!n)return;
            if(n.nodeType!==1){if(!tryPlace(n)&&!empty()){if(!newPage())return;tryPlace(n);}return;}
            if(tryPlace(n))return;
            let t=tableOnly(n);
            if(t&&t.rows.length){splitTable(t);return;}
            if(n.querySelector('table,.pagebreak')){
              const parts=fragments(n);
              if(parts.length>1){for(const p of parts){if(limit)return;if(p===null){if(!empty()&&!newPage())return;}else place(p);}return;}
            }
            if(len(n)<=260&&!empty()){if(!newPage())return;if(tryPlace(n))return;}
            if(!n.querySelector('img')&&len(n)>0){splitText(n);return;}
            if(!empty()){if(!newPage())return;if(tryPlace(n))return;}
            shrink(n);
          }
          function shrink(n){
            let box=document.createElement('div');box.appendChild(n);paper.appendChild(box);
            let zoom=1,guard=0;
            while(!fits()&&guard++<10){
              const available=paper.clientHeight-(box.offsetTop-paper.offsetTop),rendered=box.getBoundingClientRect().height||0;
              if(available<=0||rendered<=0)break;
              zoom=Math.max(0.08,zoom*Math.min(0.99,available/rendered*0.97));
              box.style.zoom=String(zoom);
            }
          }
          function textPoint(n,k){let w=document.createTreeWalker(n,NodeFilter.SHOW_TEXT);let x;while((x=w.nextNode())){if(k<=x.length)return [x,k];k-=x.length;}return [n,n.childNodes.length];}
          function piece(n,start,end){let a=textPoint(n,start),b=textPoint(n,end);let r=document.createRange();r.setStart(a[0],a[1]);r.setEnd(b[0],b[1]);return wrapClone(n,r.cloneContents());}
          // 긴 글은 지금 쪽의 남은 자리를 채우고, 자리가 없을 때만 다음 쪽으로 이어진다.
          function splitText(n){
            const total=n.textContent.length;let at=0;
            if(!empty()&&paper.clientHeight-paper.scrollHeight<paper.clientHeight*0.12){if(!newPage())return;}
            while(at<total&&!limit){
              let lo=at+1,hi=total,best=at;
              while(lo<=hi){const mid=Math.floor((lo+hi)/2);const test=piece(n,at,mid);paper.appendChild(test);const ok=fits();test.remove();if(ok){best=mid;lo=mid+1;}else hi=mid-1;}
              if(best>at){
                if(best-at<8&&!empty()){if(!newPage())return;continue;}
                let cut=best;
                if(cut<total&&cut-at>30){const segment=n.textContent.slice(at,cut);const space=segment.lastIndexOf(' ');if(space>segment.length*0.85)cut=at+space+1;}
                if(cut>at&&cut<total){const code=n.textContent.charCodeAt(cut-1);if(code>=55296&&code<=56319)cut--;}
                const chunk=piece(n,at,cut);
                if(at>0){chunk.style.textIndent='0';chunk.style.marginTop='0';}
                if(cut<total)chunk.style.marginBottom='0';
                paper.appendChild(chunk);at=cut;continue;
              }
              if(!empty()){if(!newPage())return;continue;}
              shrink(piece(n,at,total));return;
            }
          }
          function trimAfter(root,k){let left=k;const w=document.createTreeWalker(root,NodeFilter.SHOW_TEXT),drop=[];while(w.nextNode()){const t=w.currentNode;if(left<=0){drop.push(t);continue;}if(t.length>left){t.nodeValue=t.nodeValue.slice(0,left);left=0;}else left-=t.length;}for(const t of drop)if(t.parentNode)t.parentNode.removeChild(t);}
          function trimBefore(root,k){let left=k;const w=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);while(w.nextNode()){const t=w.currentNode;if(left<=0)return;if(t.length<=left){left-=t.length;t.nodeValue='';}else{t.nodeValue=t.nodeValue.slice(left);left=0;}}}
          function cutRow(row,budget){
            const cells=Array.from(row.cells),total=cells.reduce((a,c)=>a+len(c),0);
            const head=row.cloneNode(false),tail=row.cloneNode(false);
            for(const cell of cells){
              const n=len(cell),keep=total<=0?0:Math.max(0,Math.min(n,Math.round(budget*n/total)));
              const a=cell.cloneNode(true),b=cell.cloneNode(true);
              trimAfter(a,keep);trimBefore(b,keep);
              head.appendChild(a);tail.appendChild(b);
            }
            return [head,tail];
          }
          function rowPart(t,row){const part=t.cloneNode(false);for(const c of t.children)if(c.tagName==='COLGROUP')part.appendChild(c.cloneNode(true));const tb=document.createElement('tbody');part.appendChild(tb);if(row)tb.appendChild(row);return part;}
          function splitRow(t,row){
            if(Array.from(row.cells).some(c=>c.rowSpan>1))return null;
            const total=Array.from(row.cells).reduce((a,c)=>a+len(c),0);
            if(total<=0)return null;
            let lo=1,hi=total,best=0;
            while(lo<=hi){const mid=Math.floor((lo+hi)/2),part=rowPart(t,cutRow(row,mid)[0]);paper.appendChild(part);const ok=fits();part.remove();if(ok){best=mid;lo=mid+1;}else hi=mid-1;}
            if(best<=0)return null;
            const parts=cutRow(row,best);
            if(len(parts[1])<=0)return null;
            paper.appendChild(rowPart(t,parts[0]));
            return parts[1];
          }
          // 표는 줄 단위로 나누고, 한 줄이 쪽보다 길면 그 줄의 칸 글을 이어서 나눈다.
          function splitTable(t){
            const rows=Array.from(t.rows);let part=null,body=null;
            function start(){part=t.cloneNode(false);for(const c of t.children)if(c.tagName==='COLGROUP')part.appendChild(c.cloneNode(true));body=document.createElement('tbody');part.appendChild(body);paper.appendChild(part);}
            function stop(){part=null;body=null;}
            let i=0;
            while(i<rows.length&&!limit){
              if(!part)start();
              const clone=rows[i].cloneNode(true);
              body.appendChild(clone);
              if(fits()){i++;continue;}
              body.removeChild(clone);
              if(body.rows.length===0){
                part.remove();stop();
                if(!empty()){if(!newPage())return;continue;}
                const before=len(rows[i]);
                const tail=splitRow(t,rows[i]);
                if(tail&&len(tail)<before){rows[i]=tail;if(!newPage())return;continue;}
                start();body.appendChild(clone);shrink(part);stop();i++;
                if(i<rows.length&&!newPage())return;
                continue;
              }
              stop();if(!newPage())return;
            }
          }
          function normalizeTable(t){let active=[],widths=[],max=0;for(const row of t.rows){let i=0;for(const cell of row.cells){while((active[i]||0)>0)i++;let cs=Math.max(1,Math.min(100,cell.colSpan)),rs=Math.max(1,cell.rowSpan),raw=cell.getAttribute('data-orig-width')||cell.style.width;if(raw){cell.setAttribute('data-orig-width',raw);let w=parseFloat(raw);if(w>0)for(let j=i;j<i+cs;j++)widths[j]=Math.max(widths[j]||0,w/cs);}for(let j=i;j<i+cs;j++)active[j]=rs;i+=cs;max=Math.max(max,i);cell.style.width='';}active=active.map(x=>Math.max(0,(x||0)-1));}
            if(max>100||!max)return;
            const width=Math.max(200,t.clientWidth||(paper?paper.clientWidth:0)||686),floor=width*0.07;
            let known=widths.filter(x=>x>0),fallback=known.length?known.reduce((a,b)=>a+b,0)/known.length:1;
            let ws=Array.from({length:max},(_,i)=>Math.max(widths[i]||fallback,floor));
            const sum=ws.reduce((a,b)=>a+b,0);
            for(const col of Array.from(t.children))if(col.tagName==='COLGROUP')col.remove();
            let cg=document.createElement('colgroup');for(const w of ws){let col=document.createElement('col');col.style.width=(w/sum*100)+'%';cg.appendChild(col);}t.insertBefore(cg,t.firstChild);}
          // 쪽마다 거의 비어 있으면 쪽 나눔이 어긋난 것이므로 앱이 읽기 보기로 되돌린다.
          function audit(){
            const pages=dest.children.length;if(pages<3)return false;
            let thin=0;
            for(let i=0;i<pages-1;i++){const p=dest.children[i].querySelector('.paper');if(p&&p.scrollHeight<p.clientHeight*0.3)thin++;}
            return thin>Math.max(2,Math.floor((pages-1)*0.45));
          }
          function rebuild(paged,scale,line,wide){
            document.documentElement.style.setProperty('--scale',String(scale));document.documentElement.style.setProperty('--line',String(line));
            document.body.classList.toggle('wide',wide);document.body.classList.toggle('paged',paged);
            dest.replaceChildren();count=0;limit=false;
            if(paged||!wide)for(const t of src.querySelectorAll('table'))normalizeTable(t);
            if(paged){
              newPage();
              for(const n of Array.from(src.childNodes)){
                for(const node of fragments(n)){if(limit)break;if(node===null){if(!empty())newPage();}else if(node.nodeType===1||node.textContent.trim())place(node);}
                if(limit)break;
              }
              if(limit){document.body.classList.remove('paged');dest.replaceChildren();count=0;}
              else if(count>1&&empty()){sheet.remove();count--;}
            }
            window.viewerCount=count;window.viewerLimit=limit;window.viewerThin=!limit&&audit();return count;
          }
          window.viewerRebuild=rebuild;window.viewerGo=function(i){let target=dest.children[Math.max(0,Math.min(count-1,i))];if(target)target.scrollIntoView({block:'start'});};window.viewerCurrent=function(){if(!count)return 0;let y=window.scrollY+Math.min(window.innerHeight/3,200);return Math.max(1,Math.min(count,Math.floor(y/1135)+1));};
          window.viewerCount=0;window.viewerLimit=false;window.viewerThin=false;
        })();
        """;
        return "<!doctype html><html><head><meta charset='utf-8'><meta name='viewport' content='width="+(paged?"794":"device-width")+(paged?"":",initial-scale=1")+"'><meta http-equiv='Content-Security-Policy' content=\"default-src 'none'; style-src 'unsafe-inline'; img-src data:; script-src 'nonce-viewer120'\"><style>"+css+"</style></head><body><main id='source'>"+body+"</main><main id='pages'></main><script nonce='viewer120'>"+script+"viewerRebuild("+paged+","+(zoom/100.0)+","+line+","+(!tableFit)+");</script></body></html>";
    }
}
