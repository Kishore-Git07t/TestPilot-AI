/// <reference types="vite/client" />
import {useEffect,useState} from 'react'
import {createRoot} from 'react-dom/client'
import {Activity, ArrowUpRight, BookOpen, Box, ChartNoAxesColumn, ChevronDown, CircleCheck, CircleX,
  Clock3, CodeXml, Download, FileUp, FlaskConical, History, Layers3, LockKeyhole, Play, Plus, Radio,
  RotateCw, Search, ShieldCheck, Sparkles, Trash2, X} from 'lucide-react'
import sample from '../../backend/src/test/resources/contracts/items.yaml?raw'
import {api,download,label,pathOf,time} from './api'
import type {Project,Run,Report} from './api'
import {SampleCheck} from './SampleCheck'
import {OrderWorkflow} from './OrderWorkflow'
import {CoveragePanel} from './CoveragePanel'
import './style.css'

const sampleFile = () => new Blob([sample])
const targetName = 'LOCAL'
const errorText = (e:unknown) => e instanceof Error ? e.message : 'Please try again.'
const dateLabel = (run:Run) => time(run)
const passCount = (run:Run) => run.findings.filter(f=>f.verdict==='PASS').length
const runsOf = (p:Project) => pathOf(p)+'/runs'

function App(){
  const [projects,setProjects]=useState<Project[]>([])
  const [id,setId]=useState('')
  const [index,setIndex]=useState(0)
  const [history,setHistory]=useState<Run[]>([])
  const [selected,setSelected]=useState<Run>()
  const [target,setTarget]=useState(targetName)
  const [panel,setPanel]=useState('Runner')
  const [sampleStatus,setSampleStatus]=useState<number>()
  const [historyReady,setHistoryReady]=useState(false)
  const [modal,setModal]=useState('')
  const [busy,setBusy]=useState('Loading')
  const [error,setError]=useState('')
  const [query,setQuery]=useState('')
  const [report,setReport]=useState<Report>()
  const [opened,setOpened]=useState(-1)
  const project=projects.find(p=>p.id===id)
  const op=project?.contract.operations[index]
  const cases=project?.operation===index ? project.scenarios : []
  const run=selected
  const fixture=project?.fixtureOperation===index
  const orders=!!project?.orderSteps.length
  const active=panel==='Runner'&&!fixture&&!orders&&!run?'Samples':panel
  const canRun=fixture && cases.some(c=>!c.review)
  const [locked,setLocked]=useState(false)

  async function work(name:string,task:()=>Promise<void>){
    setBusy(name); setError('')
    try { await task() }
    catch(e) {
      if(errorText(e)==='Workspace key required') setLocked(true)
      setError(errorText(e))
    } finally {setBusy('')}
  }
  function reset(){
    setOpened(-1);setReport(undefined);setSelected(undefined);setPanel('Runner');setSampleStatus(undefined)
  }
  async function select(p:Project){
    reset();setTarget(targetName);setId(p.id);setQuery('');setIndex(Math.max(0,p.operation));setHistory([]);setHistoryReady(false)
    await loadHistory(p)
  }
  async function loadHistory(p:Project){
    const runs=await api<Run[]>(runsOf(p))
    if(!Array.isArray(runs)||runs.some(r=>r.projectId!==p.id))throw new Error('Project history unavailable.')
    setHistory(runs)
    setHistoryReady(true)
  }
  async function plan(p:Project,at:number,ai:boolean){
    return api<Project>(pathOf(p)+'/plan?operation='+at+'&ai='+ai,'POST')
  }
  async function openOrders(){
    const demo=projects.find(p=>p.orderSteps.length)
    if(demo)return select(demo)
    const created=await api<Project>('/orders-demo','POST')
    setProjects([...projects,created])
    await select(created)
  }
  async function create(name:string,file:Blob,others=projects){
    if(file.size>262144) throw new Error('Select a contract up to 256 KiB.')
    const created=await api<Project>('?name='+encodeURIComponent(name),'POST',file)
    const at=created.fixtureOperation
    const p=at<0?created:await plan(created,at,false)
    setProjects([...others,p]); setModal(''); await select(p)
  }
  async function load(key?:string){
    const items=await api<Project[]>('','GET',undefined,key)
    setLocked(false)
    if(items.length){setProjects(items);await select(items[0])}
    else await create('Items API',sampleFile(),[])
  }
  useEffect(()=>{void work('Loading',()=>load())},[])
  function generate(ai:boolean){
    if(!project)return
    void work(ai?'Generating with Qwen':'Preparing',async()=>{
      const next=await plan(project,index,ai)
      setProjects(projects.map(p=>p.id===id?next:p));reset()
    })
  }
  function record(result:Run){
    reset();setSelected(result);setHistory([result,...history].slice(0,100))
    setOpened(result.findings.findIndex(f=>f.verdict==='FAIL'))
  }
  function execute(){
    if(!project)return
    void work('Running',async()=>{
      const result=await api<Run>(runsOf(project)+'?target='+target,'POST')
      record(result)
    })
  }
  function explain(i:number){
    if(!project||!run)return
    void work('Investigating with Qwen',async()=>{
      setReport(await api<Report>(runsOf(project)+'/'+run.id+'/investigate?index='+i,'POST'))
    })
  }
  function openRun(r:Run){
    reset();setQuery('');setIndex(r.operation);setSelected(r);setTarget(r.target);setOpened(r.findings.findIndex(f=>f.verdict==='FAIL'))
  }
  function inspectCoverage(at:number,status?:number){
    reset();setQuery('');setIndex(at);setSampleStatus(status);setPanel(status?'Samples':'Contract')
  }
  const rows=run?run.findings.map(f=>f.scenario):cases
  const metrics=run?['PASS','FAIL'].map(v=>run.findings.filter(f=>f.verdict===v).length):[0,0]
  return <>
    <header><div className="bar">
      <div className="brand"><img src="/mark.svg" alt=""/>TestPilot <span>AI</span></div>
      <div className="choose"><Layers3/><select aria-label="Project" value={id} disabled={!!busy}
        onChange={e=>{const next=projects.find(p=>p.id===e.target.value);if(next)void work('Opening',()=>select(next))}}>
        {projects.map(p=><option key={p.id} value={p.id}>{p.name}</option>)}
      </select><ChevronDown/></div>
      <div className="spacer"/>
      <span className="local"><span/>Local only</span>
      {!orders&&<button className="demo" disabled={!!busy||locked} onClick={()=>void work('Opening Orders demo',openOrders)}>Try CRUD</button>}
      <button className="plain" onClick={()=>setModal('Guide')} aria-label="Guide"><BookOpen/>Guide</button>
      <button disabled={!!busy||locked} onClick={()=>setModal('Import API')}><Plus/>Import API</button>
    </div></header>
    <main>
      {error && <div role="alert">{error}<button className="icon" aria-label="Dismiss" onClick={()=>setError('')}><X/></button></div>}
      {busy && <div role="status"><RotateCw/>{busy}…</div>}
      {locked?<form className="card form" onSubmit={e=>{e.preventDefault();const k=String(new FormData(e.currentTarget).get('key')); void work('Unlocking',()=>load(k))}}>
        <h2>Unlock workspace</h2><input aria-label="Workspace key" name="key" type="password" required/><button>Unlock</button>
      </form>:!project||!op? !busy&&<button onClick={()=>void work('Loading',()=>load())}>Open workspace</button>:<>
      <div className="title">
        <div><h1>{project.name}</h1><small>API workspace <b>·</b> {project.contract.version.startsWith('2')?'Swagger':'OpenAPI'} {project.contract.version}</small></div>
        <button className="icon" disabled={!!busy} aria-label="Remove project" title="Remove project" onClick={()=>setModal('Remove project')}><Trash2/></button>
      </div>
      <nav>{['Runner','Samples','Contract','Coverage','History'].map((p,i)=><button className={active===p?'active':''} key={p}
        aria-current={active===p?'page':undefined} disabled={!!busy||(p==='Runner'&&!fixture&&!orders&&!run)}
        onClick={()=>{setSampleStatus(undefined);setPanel(p)}}>{[<Activity/>,<FlaskConical/>,<CodeXml/>,<ChartNoAxesColumn/>,<History/>][i]}{p}{p==='History'&&<span>{history.length}</span>}</button>)}</nav>
      <fieldset disabled={!!busy}>
      {(panel==='History'||panel==='Coverage')&&!historyReady?
        <button onClick={()=>void work('Loading history',()=>loadHistory(project))}>Reload project history</button>:
        panel==='Coverage'?<CoveragePanel key={id} project={project} history={history} openRun={openRun} inspect={inspectCoverage}/>:
        panel==='History'?<section className="card history">
        <h2>Run history</h2>
        {!history.length&&<p>Run a test plan to see its results here.</p>}
        {history.map(r=><button key={r.id} onClick={()=>openRun(r)}><Clock3/>{dateLabel(r)}<span>{label(r.target)}</span><strong>{passCount(r)}/{r.findings.length} passed</strong><ArrowUpRight/></button>)}
      </section>:<div className="layout">
        <aside className="card">
          <h2>Endpoints <span>{project.contract.operations.length}</span></h2>
          <label className="search"><Search/><input aria-label="Filter endpoints" placeholder="Filter endpoints" value={query} onChange={e=>setQuery(e.target.value)}/></label>
          <div className="ops">{project.contract.operations.map((o,i)=> (o.method+' '+o.path).toLowerCase().includes(query.toLowerCase())&&
            <button key={i} className={i===index&&!(orders&&active==='Runner')?'picked':''} onClick={()=>{setSampleStatus(undefined);setIndex(i);if(orders&&active==='Runner')setPanel('Contract');setSelected(undefined);setOpened(-1);setReport(undefined)}}>
              <em className={o.method}>{o.method}</em><code>{o.path}</code>{o.secured&&<LockKeyhole/>}
            </button>)}</div>
          <div className="policy"><ShieldCheck/><div><strong>Local sandbox</strong><p>{orders?'Every run uses a new temporary Orders API. Select an endpoint to inspect its schema.':'Only approved GETs to the built-in fixture can run.'}</p></div></div>
        </aside>
        <div className="content">
        {active==='Samples'?<SampleCheck key={id+'-'+index} project={project} index={index} initialStatus={sampleStatus} work={work}/>:
        panel==='Contract'?<section className="card schema"><h2>Operation details</h2><pre>{JSON.stringify(op,null,2)}</pre></section>:
        orders||run?.target==='LOCAL_ORDERS'?<OrderWorkflow key={project.id} project={project} run={run} work={work} record={record} reset={reset}/>:<>
          <section className="card setup">
            <div className="route"><em>{op.method}</em><code>{op.path}</code>
              <button className="plain" onClick={()=>setPanel('Contract')}><CodeXml/>Schema</button></div>
            <div className="actions">
              <label className="select"><Radio/><select aria-label="Environment" value={target} onChange={e=>{setTarget(e.target.value);reset()}}>
                <option value="LOCAL">Healthy fixture</option><option value="LOCAL_DEFECT">Simulated defect</option>
              </select><ChevronDown/></label>
              <div className="spacer"/>
              <button className="ai" onClick={()=>generate(true)}><Sparkles/>Generate with Qwen</button>
              <button className="primary" disabled={!canRun} onClick={execute}><Play/>Run tests</button>
            </div>
          </section>
          <section className="card results">
            <div className="resulthead"><h2>{run?'Run results':'Test plan'} <span>{rows.length}</span></h2>
              {run?<button onClick={()=>download(run)}><Download/>Export</button>:<small>{cases[0]?.origin==='fixture'?'Fixture template':cases[0]?.origin}</small>}</div>
            {run&&<><div className="summary">
              <div><small>Pass rate</small><strong>{Math.round(100*metrics[0]/rows.length)}%</strong></div>
              <div><small>Passed</small><strong className="ok">{metrics[0]}</strong></div>
              <div><small>Failed</small><strong className="bad">{metrics[1]}</strong></div>
              <div><small>Other</small><strong>{rows.length-metrics[0]-metrics[1]}</strong></div>
            </div><small>{time(run)} · {label(run.target)}</small></>}
            {!rows.length&&<div className="empty"><Box/><h3>No plan for this operation</h3><p>Inspect the contract or generate proposals. Execution requires GET /items/&#123;id&#125;.</p></div>}
            {rows.map((c,i)=>{
              const f=run?.findings[i],state=f?.verdict||(c.review?'REVIEW':'READY')
              return <article key={i}>
                <button className="row" aria-expanded={opened===i} onClick={()=>{setOpened(opened===i?-1:i);setReport(undefined)}}>
                  <span className={'badge '+state}>{state==='PASS'?<CircleCheck/>:state==='FAIL'?<CircleX/>:<Clock3/>}{state.replace('_',' ')}</span>
                  <div><strong>{c.category==='positive'?'Existing item':'Missing item'}</strong><small>{c.category} · id = {c.input}</small></div>
                  <div><small>Expected</small><code>{c.expected}</code></div>
                  <div><small>Actual</small><code>{f?.actual??'—'}</code></div>
                  <ChevronDown/>
                </button>
                {opened===i&&<div className="detail">
                  <p>{c.review||f?.reason||'Ready for the local fixture'}</p>
                  <code>{c.source||'No documented source'}</code>
                  {f&&<><p>Schema {f.schema} · {(f.micros/1000).toFixed(2)} ms · {f.contentType}</p>
                    {f.body&&<pre>{f.body}</pre>}
                    {f.verdict==='FAIL'&&<button className="ai" onClick={()=>explain(i)}><Sparkles/>Investigate failure</button>}
                    {report&&<div className="analysis"><h3>Recorded facts</h3>{report.evidence.map(e=><p key={e.tool}>{e.fact}</p>)}<h3>Qwen hypothesis</h3><p>{report.hypothesis}</p><h3>Suggested check</h3><p>{report.nextCheck}</p></div>}
                  </>}
                </div>}
              </article>})}
            <div className="foot">{run?<button className="plain" onClick={reset}>Back to test plan</button>:<button className="plain" onClick={()=>generate(false)}><RotateCw/>Use fixture template</button>}<span>Local execution only</span></div>
          </section>
        </>}
        </div>
      </div>}
      </fieldset>
      </>}
    </main>
    {modal&&<dialog open aria-label={modal}><div className="card form">
      <div className="resulthead"><h2>{modal}</h2><button className="icon" aria-label="Close" onClick={()=>{setModal('');setError('')}}><X/></button></div>
      {modal==='Import API'?<form onSubmit={e=>{
        e.preventDefault();const data=new FormData(e.currentTarget)
        void work('Importing',()=>create(String(data.get('name')),data.get('file') as File))
      }}>
        <p>Use synthetic data only. Remove credentials, tokens and personal information before importing.</p>
        <label>Project name<input required maxLength={60} name="name" placeholder="My API"/></label>
        <label>OpenAPI or Swagger · 256 KiB max<input name="file" type="file" required accept=".yaml,.yml,.json"/></label>
        {error&&<p role="alert">{error}</p>}
        <button className="primary" disabled={!!busy}><FileUp/>Import contract</button>
      </form>:modal==='Guide'?<>
        <p>Start with the Items API. Run the healthy fixture, then switch to Simulated defect. The missing item will return 200 instead of 404.</p>
        <p>Choose Try CRUD to review the Orders demo. It checks successful changes, invalid and duplicate orders, and writes after deletion. Open Coverage to see all 11 documented responses.</p>
        <p>For other operations, open Samples and compare synthetic JSON with a documented response. No request goes to the imported API.</p>
        <p>Open Coverage to see which documented statuses have completed checks. Select an untested status to try a sample without sending a request.</p>
        <p>Expand a failure to investigate with Qwen. Start local Ollama with cloud disabled on port 11439 first. The template works without a model.</p>
        <button onClick={()=>void work('Loading',()=>create('Items API',sampleFile()))} disabled={!!busy}>Load sample</button>
      </>:project&&<>
        <p>Remove {project.name} and its run history? This cannot be undone.</p>
        <button className="bad" disabled={!!busy} onClick={()=>void work('Removing',async()=>{
          await api(pathOf(project),'DELETE');setModal('');setProjects([]);setId('');await load()
        })}>Confirm removal</button>
      </>}
    </div></dialog>}
  </>
}

createRoot(document.getElementById('root')!).render(<App/>)
