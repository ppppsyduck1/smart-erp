export function csvValue(value) {
  const text=String(value??'');
  const safe=typeof value==='string' && /^\s*[=+@-]/.test(text)?"'"+text:text;
  return '"'+safe.replaceAll('"','""')+'"';
}

export function grid({parent,title,rows,columns,actions,el,button}) {
  const toolbar=el('div',parent,null,'tools');
  const search=el('input',toolbar);
  search.type='search';
  search.placeholder='搜索当前表格';
  search.setAttribute('aria-label','搜索'+title);
  const entry=rows.map(row=>({row,cells:columns.map(c=>c.get(row))}));
  let filtered=entry, page=0;
  const size=12;
  button(toolbar,'导出 CSV',()=>{
    const lines=[columns.map(c=>c.title),...filtered.map(item=>item.cells)];
    const csv=lines.map(line=>line.map(csvValue).join(',')).join('\r\n');
    const link=document.createElement('a');
    link.href=URL.createObjectURL(new Blob(['\ufeff',csv],{type:'text/csv;charset=utf-8'}));
    link.download=title+'.csv';
    link.click();
    setTimeout(()=>URL.revokeObjectURL(link.href),1000);
  });
  const t=el('table',el('div',parent,null,'scroll'));
  const head=el('tr',el('thead',t));
  columns.forEach(c=>el('th',head,c.title));
  if(actions)el('th',head,'操作');
  const tbody=el('tbody',t);
  const bar=el('div',parent,null,'tools');
  const status=el('span',bar);
  const back=el('button',bar,'上一页'), next=el('button',bar,'下一页');
  function draw(){
    tbody.replaceChildren();
    for(const item of filtered.slice(page*size,(page+1)*size)){
      const tr=el('tr',tbody);
      item.cells.forEach((v,i)=>{
        const td=el('td',tr,v??'—');
        if(['state','result','action'].includes(columns[i].key)){
          td.textContent='';
          el('span',td,v,'badge '+item.row[columns[i].key]);
        }
      });
      if(actions)actions(item.row,el('td',tr));
    }
    status.textContent=filtered.length+' 条 · 第 '+(page+1)+' / '+Math.max(1,Math.ceil(filtered.length/size))+' 页';
    back.disabled=!page;next.disabled=(page+1)*size>=filtered.length;
  }
  back.onclick=()=>{page--;draw()};
  next.onclick=()=>{page++;draw()};
  search.oninput=()=>{
    filtered=entry.filter(item=>item.cells.join(' ').toLowerCase().includes(search.value.trim().toLowerCase()));
    page=0;draw();
  };
  draw();
}
