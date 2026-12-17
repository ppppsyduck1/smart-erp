import {grid} from './grid.js';
const $ = s => document.querySelector(s);
const body = $('#body');
let token, admin, page, timer, generation=0, lists={};
const pages = {home:'业务概览', warehouses:'仓库',skus:'商品与物料',partners:'往来单位',
  orders:'采购与销售', stock:'库存余额',history:'库存流水',bom:'物料清单',plan:'物料需求',build:'生产组装',finance:'发票核对',users:'人员权限'};
pages.jobs='生产工单';
pages.cash='收付款核销';
pages.summary='经营报表';
pages.password='修改密码';
const labels = {current:'当前密码',next:'新密码',repeat:'确认新密码',code:'编码',name:'名称',doc:'订单号',ref:'流水号',wh:'仓库',sku:'物料',partner:'往来单位',kind:'类型',
  qty:'数量',price:'单价',done:'已收发',state:'状态',reserved:'预占',available:'可用',settled_value:'已收发金额',
  action_type:'操作',amount:'数量',actor:'操作人 ID',created_at:'时间',delta:'库存变化',lock_delta:'预占变化',
  parent_code:'父件',component:'子件',units:'单件用量',gross:'毛需求',incoming:'在途',net:'净需求',action:'建议',
  invoice:'发票号',billed:'开票数量',invoice_price:'发票单价',actual:'实际金额',difference:'金额差',result:'核对结果',
  username:'用户名',roleCode:'角色',password:'密码',child:'子件',parent:'父件'};
const words = {SALE:'销售',BUY:'采购',OPEN:'待执行',PARTIAL:'部分完成',DONE:'已完成',CANCELLED:'已取消',
  RECEIVE:'收货',CANCEL:'取消',SHIP:'发货',RESERVE:'预占',BUILD:'组装',MAKE:'生产',OK:'充足',PENDING:'未开票',
  MATCH:'一致',MISMATCH:'有差异',ADMIN:'管理员',STAFF:'员工'};
Object.assign(labels,{batch:'主单号',contact:'联系人',lead_days:'采购周期（天）',leadDays:'采购周期（天）',enabled:'启用'});
Object.assign(words,{REJECTED:'已驳回',PENDING:'待审核'});
Object.assign(labels,{job:'工单号',remaining_need:'剩余用量',shortage:'缺料',safety:'安全库存',lot:'批量倍数',safety_qty:'安全库存',lot_size:'批量倍数',suggested:'建议数量',incoming:'在途及在制'});
Object.assign(words,{PLANNED:'待开工',RUNNING:'生产中',WO_start:'开工预占',WO_finish:'完工',WO_cancel:'取消工单'});
Object.assign(labels,{paid:'已核销',outstanding:'待核销',amount:'金额',actual:'收发金额'});
function el(tag,parent,text,cls){
  const node=document.createElement(tag);
  if(text!=null) node.textContent=text;
  if(cls) node.className=cls;
  parent.append(node);
  return node;
}
function notify(text){
  clearTimeout(timer);
  $('#notice').textContent=text;
  $('#notice').hidden=false;
  timer=setTimeout(()=>$('#notice').hidden=true,3800);
}
function logout(){
  token=null; generation++; lists={}; body.replaceChildren();
  $('#app').hidden=true; $('#gate').hidden=false;
}
$('#logout').onclick=logout;
async function api(path,method='GET',data){
  const headers={'Content-Type':'application/json'};
  if(token) headers.Authorization='Bearer '+token;
  const res=await fetch('/api/'+path,{method,headers,body:JSON.stringify(data)});
  if(res.status===401) logout();
  const result=await res.json();
  if(!res.ok) throw Error(result.message||'操作失败');
  return result.data;
}
const read = path => api('erp/'+path);
function button(parent,text,action){
  const b=el('button',parent,text);
  b.onclick=async()=>{
    b.disabled=true;
    try{await action()}catch(e){notify(e.message)}finally{b.disabled=false}
  };
  return b;
}
function card(title,note){
  const c=el('article',body);
  el('h2',c,title);
  if(note) el('p',c,note);
  return c;
}
function table(title,rows,actions){
  const c=card(title+' · '+rows.length);
  if(!rows.length) return el('p',c,'暂无记录');
  const columns=Object.keys(rows[0]).map(key=>({
    key,title:key==='amount'&&page==='history'?'数量':labels[key]||key,
    get(row){
      const v=row[key];
      if(key==='enabled')return Number(v)?'是':'否';
      if(key==='result'&&v==='PENDING')return '未开票';
      if(key==='created_at')return new Date(v).toLocaleString();
      return ['kind','state','action_type','action','result','roleCode'].includes(key)?words[v]||v:v;
    }
  }));
  grid({parent:c,title,rows,columns,actions,el,button});
}
function form(title,fields,action,note){
  const f=el('form',card(title,note));
  for(const [k,type] of Object.entries(fields)){
    const label=el('label',f,labels[k]||k);
    const input=el(Array.isArray(type)?'select':'input',label);
    input.name=k; input.required=true;
    if(Array.isArray(type)){
      if(!type.length) el('option',input,'请先建档').value='';
      type.forEach(x=>el('option',input,x.name?x.code+' · '+x.name:words[x]||x).value=x.code||x);
    } else if(type==='money'||type==='qty'||type==='zero'){
      input.type='number';input.step=type==='money'?'0.01':'1';input.min=type==='zero'?0:input.step;
    } else if(type==='code'){
      input.pattern='[A-Z0-9_\\-]{1,32}';input.placeholder='大写字母或数字';
    } else input.type=type;
    if(type==='password')input.autocomplete=k==='current'?'current-password':'new-password';
  }
  const submit=el('button',f,title);
  f.onsubmit=async e=>{
    e.preventDefault();submit.disabled=true;
    try{ await action(Object.fromEntries(new FormData(f))) }
    catch(e){notify(e.message)}
    finally{submit.disabled=false}
  };
  return f;
}
async function save(path,data,method='POST'){
  await api(path,method,data);
  notify('操作成功');await show(page);
}
const report=k=>read('reports/'+k);
async function show(key){
  const id=++generation;
  page=key;
  $('header h1').textContent=pages[key];
  document.querySelectorAll('nav button').forEach(b=>b.classList.toggle('active',b.textContent===pages[key]));
  body.replaceChildren();
  try{
    if(key==='password'){
      form('更新密码',{current:'password',next:'password',repeat:'password'},async d=>{
        if(d.next!==d.repeat)return notify('两次输入的密码不一致');
        await api('auth/password','PUT',{current:d.current,next:d.next});
        logout();notify('修改成功，请使用新密码登录');
      },'至少 12 个字符，最多 72 个 UTF-8 字节。修改后所有旧登录失效，本机初始密码也将失效。');
      return;
    }
    const [warehouses,skus,partners]=await Promise.all(['warehouses','skus','partners'].map(t=>read('catalog/'+t)));
    if(id!==generation)return;
    lists={warehouses,skus,partners};
    if(Object.hasOwn(lists,key)){
      const path='erp/catalog/'+key;
      if(admin) form('新增'+pages[key],{code:'code',name:'text'},d=>save(path,d));
      table(pages[key],lists[key],admin?(r,td)=>{
        if(key==='skus')button(td,'计划参数',()=>{
          body.replaceChildren();
          const f=form('保存参数',{safety:'zero',lot:'qty'},d=>save('erp/policy/'+r.code,d,'PUT'),r.name);
          f.elements.safety.value=r.safety_qty;f.elements.lot.value=r.lot_size;
          button(body,'返回',()=>show(key));
        });
        if(key==='partners')button(td,'供应设置',()=>{
          body.replaceChildren();
          const f=form('保存设置',{contact:'text',leadDays:'zero',enabled:['启用','停用']},
            d=>save('erp/partners/'+r.code,{...d,enabled:d.enabled==='启用'},'PUT'),r.name+' · 停用后不能新建订单');
          f.elements.contact.required=false;
          f.elements.contact.value=r.contact;
          f.elements.leadDays.value=r.lead_days;
          f.elements.enabled.value=Number(r.enabled)?'启用':'停用';
          button(body,'返回',()=>show(key));
        });
        button(td,'改名',()=>{const name=prompt('新名称',r.name);if(name)return save(path,{code:r.code,name},'PUT')});
        button(td,'删除',()=>confirm('确认删除 '+r.code+'？')&&save(path+'/'+r.code,undefined,'DELETE'));
      }:null);
      return;
    }
    const rows=await ({cash:()=>read('balances'),summary:()=>read('summary'),home:()=>report('orders'),orders:()=>report('orders'),stock:()=>report('stock'),
      history:()=>report('history'),bom:()=>read('bom'),finance:()=>read('reconciliation'),
      build:()=>report('stock'),users:()=>api('users'),plan:()=>[],jobs:()=>read('jobs')})[key]();
    if(id!==generation)return;
    if(key==='home'){
      const depleted=await read('depleted');
      if(id!==generation)return;
      const stats=el('div',body,null,'stats');
      el('b',el('article',stats,'可用量为零的库存行'),depleted);
      for(const [title,n] of [['仓库',warehouses.length],['物料',skus.length],['往来单位',partners.length],['待执行订单',rows.filter(r=>['OPEN','PARTIAL'].includes(r.state)).length]]){
        el('b',el('article',stats,title),n);
      }
      if(!rows.length) card('从第一笔采购开始','先建仓库、物料和往来单位，再创建采购单。收货后即可查看库存和流水。');
      table('待执行订单',rows.filter(r=>['OPEN','PARTIAL'].includes(r.state)));
    } else if(key==='orders'){
      if(admin){
        const fields={doc:'code',kind:['BUY','SALE'],wh:warehouses,partner:partners.filter(p=>Number(p.enabled)),sku:skus,qty:'qty',price:'money'};
        const f=form('提交订单',fields,d=>{
          const lines=Array.from(f.querySelectorAll('[name=sku]'),(s,i)=>({
            sku:s.value,qty:f.querySelectorAll('[name=qty]')[i].value,price:f.querySelectorAll('[name=price]')[i].value
          }));
          return save('erp/batches',{doc:d.doc,kind:d.kind,wh:d.wh,partner:d.partner,lines});
        },'采购单整单审核后按行收货。销售单提交时预占全部明细，缺货则整单回滚。');
        const more=button(f.parentNode,'＋ 添加物料',()=>{
          for(const name of ['sku','qty','price']){
            const copy=f.querySelector('[name='+name+']').parentNode.cloneNode(true);
            if(name!=='sku')copy.querySelector('input').value='';
            f.insertBefore(copy,f.lastChild);
          }
        });
        button(f.parentNode,'移除末行',()=>{
          if(f.querySelectorAll('[name=sku]').length>1)
            for(let i=0;i<3;i++)f.lastChild.previousSibling.remove();
        });
      }
      table('订单',rows,admin?(r,td)=>{
        if(r.state==='PENDING'){
          for(const [decision,title] of [['approve','通过'],['reject','驳回']])
            button(td,title+'整单',()=>confirm(title+'采购单 '+r.batch+' 的全部明细？')&&save('erp/batches/'+r.batch+'/'+decision));
          return;
        }
        if(!['OPEN','PARTIAL'].includes(r.state))return;
        const path='erp/orders/'+r.doc;
        button(td,r.kind==='BUY'?'收货':'发货',()=>{
          const qty=prompt('本次数量',r.qty-r.done); if(!qty)return;
          const ref=prompt('唯一流水号，重试请使用原编号'); if(ref)return save(path+'/post',{ref,qty});
        });
        button(td,'取消余量',()=>{
          const ref=prompt('取消剩余数量？输入新的流水号确认');
          if(ref&&/^[A-Z0-9_-]{1,32}$/.test(ref))return save(path+'/cancel/'+ref);
          if(ref)notify('流水号格式错误');
        });
      }:null);
    } else if(key==='bom'){
      if(admin)form('保存用量',{parent:skus,child:skus,units:'zero'},d=>save('erp/bom',d,'PUT'),'用量设为 0 会移除该子件。');
      table('物料结构',rows);
    } else if(key==='plan'){
      form('计算需求',{wh:warehouses,sku:skus,qty:'qty'},async d=>{
        const needs=await read('plan?'+new URLSearchParams(d));
        if(id!==generation)return;
        while(body.children.length>1)body.lastChild.remove();
        table('需求明细',needs);
      },'抵扣可用库存、在途采购和在制产量，补足安全库存后按批量倍数向上取整。仅作计划。');
    } else if(key==='jobs'){
      form('创建工单',{job:'code',wh:warehouses,sku:skus,qty:'qty'},d=>save('erp/jobs',d),'创建时冻结用料表，开工预占，完工时同步扣料和入库。');
      table('生产工单',rows,(r,td)=>{
        if(!['PLANNED','RUNNING'].includes(r.state))return;
        const run=action=>{
          const qty=action==='finish'?prompt('本次完工数量',r.qty-r.done):'0';
          if(!qty)return;
          const ref=prompt('请输入本次操作的唯一流水号');
          if(ref)return save('erp/jobs/'+r.job+'/'+action,{qty,ref});
        };
        button(td,r.state==='PLANNED'?'开工':'完工',()=>run(r.state==='PLANNED'?'start':'finish'));
        button(td,'取消余量',()=>run('cancel'));
      });
      const shortages=await read('shortages');
      if(id===generation)table('逐单用料与缺料',shortages);
    } else if(key==='build'){
      form('领料并完工',{ref:'code',wh:warehouses,sku:skus,qty:'qty'},d=>save('erp/build',d),'按一层物料清单领料。多层产品请先完成半成品组装。');
      table('现有库存',rows);
    } else if(key==='finance'){
      form('登记发票',{invoice:'code',doc:rows.filter(r=>!r.invoice).map(r=>({code:r.doc,name:r.partner})),billed:'qty',price:'money'},d=>save('erp/invoices',d),'一单一票，金额差为开票金额减实际收发金额。');
      table('对账结果',rows);
    } else if(key==='cash'){
      const open=rows.filter(r=>Number(r.outstanding)>0);
      if(open.length)form('确认核销',{ref:'code',doc:open.map(r=>({code:r.doc,name:(r.kind==='BUY'?'付款':'收款')+' · '+r.partner+' · '+r.outstanding})),amount:'money'},
        d=>confirm('确认登记 '+d.doc+' 的 '+d.amount+' 元流水？')&&save('erp/payments',d),'只登记已发生的收付款，不会发起银行转账。');
      table('逐行应收应付',rows);
      const history=await read('payments');
      if(id===generation)table('收付款流水',history);
    } else if(key==='summary'){
      const stats=el('div',body,null,'stats');
      for(const [kind,k,title] of [['BUY','outstanding','待付'],['SALE','outstanding','待收'],['BUY','paid','已付'],['SALE','paid','已收']]){
        const amount=rows.filter(r=>r.kind===kind).reduce((n,r)=>n+Number(r[k]),0);
        el('b',el('article',stats,title),'¥'+amount.toFixed(2));
      }
      table('往来单位汇总',rows);
    } else if(key==='users'){
      form('新建员工',{username:'text',password:'password'},d=>save('users',d),'用户名为 3–40 位字母、数字或下划线，密码至少 12 个字符。');
      table('账号',rows,(r,td)=>{
        if(r.username==='admin')return;
        if(r.roleCode==='STAFF') button(td,'重置密码',()=>{
          body.replaceChildren();
          form('重置密码',{next:'password',repeat:'password'},d=>{
            if(d.next!==d.repeat)return notify('两次输入的密码不一致');
            return save('users/'+r.id+'/password',{next:d.next},'PUT');
          },'目标员工：'+r.username+'。至少 12 个字符，提交后该员工需要重新登录。');
          button(body,'返回',()=>show('users'));
        });
        button(td,'切换角色',()=>confirm('确认切换 '+r.username+' 的权限？')&&save('users/'+r.id+'/role',{role:r.roleCode==='ADMIN'?'STAFF':'ADMIN'},'PUT'));
      });
    } else table(pages[key],rows);
  } catch(e){notify(e.message)}
}
$('#login').onsubmit=async e=>{
  e.preventDefault();$('#error').textContent='';
  const data=Object.fromEntries(new FormData(e.target));
  e.target.elements.password.value='';
  try{
    token=(await api('auth/login','POST',data)).token;
    const me=await api('auth/me');
    admin=me.permissions.includes('warehouse:write');
    $('#user').textContent=me.user.username+' · '+words[me.user.roleCode];
    $('#gate').hidden=true;$('#app').hidden=false;
    const nav=$('nav');nav.replaceChildren();
    for(const k of ['home','warehouses','skus','partners','orders','stock','history','bom','plan','jobs','build','finance','cash','summary','users','password']){
      const v=pages[k];
      if(!admin&&['finance','build','users','jobs','cash','summary'].includes(k))continue;
      const section={warehouses:'基础资料',orders:'进销存',bom:'生产计划',finance:'业财核对',users:'系统'}[k];
      if(section)el('small',nav,section);
      button(nav,v,()=>show(k));
    }
    await show('home');
  }catch(err){logout();$('#error').textContent=err.message}
};
