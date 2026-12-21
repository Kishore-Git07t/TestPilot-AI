import {useEffect,useRef,useState} from 'react'
import {ChevronDown, FlaskConical, LockKeyhole} from 'lucide-react'
import {api,pathOf} from './api'
import type {Project,SampleResult} from './api'

type Props = {
  project:Project
  index:number
  initialStatus?:number
  work:(name:string,task:()=>Promise<void>)=>Promise<void>
}

export function SampleCheck({project,index,initialStatus,work}:Props){
  const op=project.contract.operations[index]
  const codes=Object.keys(op.responses).sort()
  const [expected,setExpected]=useState(initialStatus?String(initialStatus):codes[0]??'')
  const [actual,setActual]=useState(expected)
  const [body,setBody]=useState('')
  const [result,setResult]=useState<SampleResult>()
  const verdict=useRef<HTMLDivElement>(null)
  const schema=op.responses[expected]
  const size=new Blob([body]).size
  const validStatus=/^[1-5][0-9]{2}$/.test(actual)

  useEffect(()=>{
    if(result) verdict.current?.scrollIntoView({block:'nearest'})
  },[result])

  function compare(){
    setResult(undefined)
    const params=new URLSearchParams({operation:String(index),expected,actual})
    void work('Checking sample',async()=>{
      setResult(await api<SampleResult>(pathOf(project)+'/sample?'+params,'POST',new Blob([body])))
    })
  }

  return <section className="card sample">
    <div className="route"><em>{op.method}</em><code>{op.path}</code>
      {op.secured&&<LockKeyhole aria-label="Protected operation"/>}
    </div>
    <h2>Check a response sample</h2>
    <p>Compare synthetic data with the contract. Samples stay local and are never saved to history.
      {op.secured?' No credentials are needed.':''}</p>
    {project.orderSteps.length>0?<p className="scope">Use Runner for the approved order sequence. Samples never change an order.</p>:
      project.fixtureOperation!==index&&<p className="scope">Sample checks only. The runner cannot send this request.</p>}
    {!codes.length?<p>No explicit HTTP status is documented for this operation. Add a numeric response code to check a sample.</p>:
      <form onSubmit={event=>{event.preventDefault();compare()}}>
        <div className="sample-fields">
          <label>Expected status
            <span className="select"><select value={expected} onChange={event=>{
              setExpected(event.target.value);setActual(event.target.value);setResult(undefined)
            }}>{codes.map(code=><option key={code}>{code}</option>)}</select><ChevronDown/></span>
          </label>
          <label>Sample status
            <input value={actual} inputMode="numeric" pattern="[1-5][0-9]{2}" maxLength={3} required aria-invalid={!validStatus}
              onChange={event=>{setActual(event.target.value);setResult(undefined)}}/>
          </label>
        </div>
        {!validStatus&&<p className="bad">Enter a status from 100 to 599.</p>}
        {schema==null?<p>{expected==='204'?'A 204 response must have an empty body.':'No schema is documented. Only the status can be checked.'}</p>:
          <details><summary>Expected schema for {expected}</summary><pre>{JSON.stringify(schema,null,2)}</pre></details>}
        <label htmlFor="sample-body">Sample body</label>
        <textarea id="sample-body" rows={6} autoComplete="off" spellCheck={false}
          placeholder={expected==='204'?'Leave empty for 204':'Paste synthetic JSON here'}
          aria-describedby="sample-hint" value={body} onChange={event=>{setBody(event.target.value);setResult(undefined)}}/>
        <div id="sample-hint"><small>Never include credentials or personal data.</small>
          <small className={size>4096?'bad':''}>{size} / 4096 bytes</small></div>
        <div className="actions">
          <button className="primary" disabled={size>4096||!validStatus}><FlaskConical/>Check sample</button>
          <button type="button" className="plain" onClick={()=>{setBody('');setActual(expected);setResult(undefined)}}>Clear</button>
        </div>
        <div aria-live="polite">
          {result&&<div className="sample-verdict" ref={verdict}>
            <div><span className={'badge '+result.check.verdict}>{result.check.verdict}</span>
              <strong>{result.check.reason}</strong></div>
            <p>Expected {expected} · Sample {actual} · Schema {result.check.schema.replaceAll('_',' ').toLowerCase()}</p>
            <code>{result.source}</code>
          </div>}
        </div>
      </form>}
  </section>
}
