import {chromium} from 'playwright-core'
import assert from 'node:assert/strict'
import {fileURLToPath} from 'node:url'

const port = Number(process.argv[2])
assert(Number.isInteger(port) && port > 0 && port < 65536)
const base = 'http://127.0.0.1:' + port
const browser = await chromium.launch({channel:'chrome',headless:true})
const page = await browser.newPage({viewport:{width:1366,height:870}})
const errors = []
page.on('pageerror',e=>errors.push(e.message))
page.on('console',msg=>{if(msg.type()==='error') console.error(msg.text().slice(0,200))})
await page.route('**/*',route=>new URL(route.request().url()).origin===base ? route.continue() : route.abort())
const click = name => page.getByRole('button',{name,exact:true}).click()
const shot = name => page.screenshot({path:fileURLToPath(new URL('../backend/target/'+name+'.png',import.meta.url)),fullPage:true})
page.setDefaultTimeout(15000)
try {
  await page.goto(base)
  await page.getByText('Missing item',{exact:true}).waitFor()
  await shot('runner')
  await click('Run tests')
  await page.getByText('100%',{exact:true}).waitFor()
  await page.getByLabel('Environment').selectOption('LOCAL_DEFECT')
  await click('Run tests')
  await page.getByText('Status differs',{exact:true}).waitFor()
  await shot('results')
  if(process.env.TESTPILOT_LIVE_QWEN==='1'){
    await click('Investigate failure')
    await page.getByText('Qwen hypothesis').waitFor({timeout:180000})
    await shot('investigation')
    await click('Generate with Qwen')
    await page.getByText('qwen2.5:1.5b').waitFor({timeout:95000})
  }
  await page.getByRole('button',{name:/History/}).click()
  assert.equal(await page.locator('.history button').count(),2)
  await page.locator('.history button').first().click()
  const download = page.waitForEvent('download')
  await click('Export')
  assert.match((await download).suggestedFilename(),/^testpilot-.*\.json$/)
  await click('Import API')
  await page.getByLabel('Project name').fill('Imported')
  await page.locator('input[type=file]').setInputFiles(fileURLToPath(new URL('../backend/src/test/resources/contracts/items.yaml',import.meta.url)))
  await click('Import contract')
  await page.getByRole('heading',{name:'Imported'}).waitFor()
  await page.setViewportSize({width:390,height:844})
  await click('Run tests')
  await page.getByText('100%',{exact:true}).waitFor()
  await shot('mobile')
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true)
  await click('Contract')
  await page.getByText('Operation details').waitFor()
  await click('Remove project')
  await click('Confirm removal')
  await page.getByRole('heading',{name:'Items API'}).waitFor()
  assert.deepEqual(errors,[])
  console.log('Dashboard replay passed')
} catch (error) {
  await shot('error')
  throw error
} finally {
  await browser.close()
}
