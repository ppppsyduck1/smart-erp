// Run only on an isolated test instance with a disposable database.
// Run acceptance.ps1 with -Browser to seed the products and orders used below.
const { chromium } = require(process.env.ERP_PLAYWRIGHT || 'playwright-core');
const assert = require('node:assert/strict');
async function run() {
  const url = new URL(process.env.ERP_TEST_URL);
  assert.equal(url.hostname, '127.0.0.1');
  assert.notEqual(url.port, '8082');
  const browser = await chromium.launch({channel:'msedge',headless:true});
  try {
    const page = await browser.newPage();
    page.setDefaultTimeout(6000);
    const errors = [];
    page.on('pageerror', e=>errors.push(e.message));
    page.on('response', r=>{if(r.status()>=400)errors.push(r.url().split('?')[0])});
    const click = name=>page.getByRole('button',{name,exact:true}).click();
    const input = name=>page.locator('form:visible [name='+name+']').first();
    await page.goto(url.href);
    await input('password').fill(process.env.ERP_ADMIN_PASSWORD);
    await click('登录 →');
    await click('采购与销售');
    await input('doc').fill('UIBUY');
    await input('sku').selectOption('PC');
    await input('qty').fill('3');
    await input('price').fill('6.50');
    await click('＋ 添加物料');
    await page.locator('[name=sku]').last().selectOption('RAM16');
    await page.locator('[name=qty]').last().fill('5');
    await page.locator('[name=price]').last().fill('12');
    await click('提交订单');
    const search=page.getByPlaceholder('搜索当前表格');
    await page.getByText('操作成功',{exact:true}).waitFor();
    await search.fill('UIBUY');
    await page.getByText('UIBUY-2',{exact:true}).waitFor();
    assert.equal(await page.locator('tbody tr').count(),2);
    page.once('dialog',d=>d.accept());
    await page.getByText('通过整单',{exact:true}).first().click();
    await page.getByText('通过整单',{exact:true}).first().waitFor({state:'hidden'});
    for(const [nav,title] of [['生产工单','生产工单 ·'],['收付款核销','逐行应收应付'],['经营报表','往来单位汇总']]){
      await click(nav);
      await page.locator('h2').filter({hasText:title}).waitFor();
    }
    const download=page.waitForEvent('download');
    await click('导出 CSV');
    assert.match((await download).suggestedFilename(),/csv$/);
    await page.setViewportSize({width:390,height:844});
    assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
    await click('退出');
    await clickLoginVisible();
    async function clickLoginVisible(){await page.locator('#login').waitFor()}
    assert.deepEqual(errors,[]);
    console.log('Edge UI PASS');
  } finally {await browser.close()}
}
run().catch(e=>{console.error(e.message);process.exitCode=1});
