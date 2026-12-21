import {useRef} from 'react'
import {ChevronDown, Download, Play, ShieldCheck} from 'lucide-react'
import {api,download,pathOf,time} from './api'
import type {Project,Run} from './api'

type Props = {
  project:Project
  run?:Run
  work:(name:string,task:()=>Promise<void>)=>Promise<void>
  record:(run:Run)=>void
  reset:()=>void
}

export function OrderWorkflow({project,run,work,record,reset}:Props){
  const dialog=useRef<HTMLDialogElement>(null)
  const ticket=useRef('')
  const path=pathOf(project)+'/orders/'
  // An older stored plan can still supply evidence, but cannot authorize new requests.
  const archived=!!run&&!project.orderSteps.length
  const steps=archived?run.findings.map(({scenario})=>{
    const [method,path]=scenario.category.split(' ')
    return {method,path,title:scenario.category,body:'',expected:scenario.expected}
  }):project.orderSteps
  const passed=run?.findings.filter(f=>f.verdict==='PASS').length

  function review(){
    void work('Preparing review',async()=>{
      ticket.current=(await api<{ticket:string}>(path+'review','POST')).ticket
      dialog.current?.showModal()
    })
  }
  function decide(approved:boolean){
    const current=ticket.current
    if(!current)return
    ticket.current=''
    dialog.current?.close()
    void work(approved?'Running order lifecycle':'Cancelling review',async()=>{
      if(!approved){
        await api(path+'cancel','POST',new Blob(['cancel:'+current]))
        return
      }
      try{
        record(await api<Run>(path+'confirm','POST',new Blob(['approve:'+current])))
      }catch(error){
        if(error instanceof Error&&error.message.startsWith('Invalid request')){
          throw new Error('This approval is no longer valid. Review the order sequence again.')
        }
        throw error
      }
    })
  }

  return <>
    <section className="card setup orders">
      <div className="resulthead">
        <div><h2>Order lifecycle</h2><small>Local HTTP · One disposable order</small></div>
        {run?<button key="export" onClick={()=>download(run)}><Download/>Export</button>:
          <button className="primary" onClick={review}><Play/>Review &amp; run</button>}
      </div>
      {run?<div className="order-outcome">
        <strong className={passed===steps.length?'ok':'bad'}>{passed} of {steps.length} passed</strong>
        <small>{time(run)} · Temporary server closed</small>
      </div>:<p>Create, replace, ship and delete order #1. Five additional checks verify that the API rejects missing lines, duplicate IDs and changes after deletion.</p>}
      {archived&&<p>Saved run from an earlier plan. Choose Try CRUD to open the current demo.</p>}
    </section>
    <section className="card results orders" key={run?.id??'plan'}>
      <div className="resulthead"><h2>{run?'Run results':'Request sequence'} <span>{steps.length}</span></h2>
        <small>{run?'Expected → actual':'Expected status'}</small></div>
      {steps.map((step,i)=>{
        const finding=run?.findings[i]
        return <details className="order-step" key={i} open={finding?.verdict==='FAIL'}>
          <summary>
            <small>{i+1}</small>
            <em className={step.method}>{step.method}</em>
            <div><strong>{step.title}</strong><code>{step.path}</code></div>
            <code>{step.expected}{finding&&' → '+(finding.actual??'—')}</code>
            {finding&&<span className={'badge '+finding.verdict}>{finding.verdict.replaceAll('_',' ')}</span>}
            <ChevronDown/>
          </summary>
          <div className="detail">
            <p>{finding?.reason??'Contract reference'}</p>
            <code>{(finding?.scenario??project.scenarios[i]).source}</code>
            {step.body&&<><h3>Request body</h3><pre>{step.body}</pre></>}
            {finding&&<>
              <p>Schema {finding.schema} · {(finding.micros/1000).toFixed(2)} ms</p>
              {finding.body&&<><h3>Response body</h3><pre>{finding.body}</pre></>}
            </>}
          </div>
        </details>
      })}
      {run&&<button className="plain" onClick={reset}>{archived?'Back to project':'Back to request sequence'}</button>}
    </section>
    <dialog className="order-review" ref={dialog} aria-labelledby="review-title"
      onCancel={event=>{event.preventDefault();decide(false)}}>
      <div className="card form">
        <h2 id="review-title"><ShieldCheck/> Approve one local run?</h2>
        <p>{steps.length} requests on a fresh local server. Four change order #1, five should be rejected and four read it back. The server closes after the run.</p>
        {steps.filter(step=>step.method!=='GET').map(step=>
          <details className="order-write" key={step.title}>
            <summary>
              <em className={step.method}>{step.method}</em>
              <span>{step.title}<code>{step.path}</code></span>
              <code>→ {step.expected}</code><ChevronDown/>
            </summary>
            {step.body?<pre>{step.body}</pre>:<small>No request body</small>}
          </details>)}
        <p>Expand a request to review its body. Approval expires in two minutes.</p>
        <div className="actions">
          <button onClick={()=>decide(false)}>Cancel</button>
          <button className="primary" onClick={()=>decide(true)}>Approve and run</button>
        </div>
      </div>
    </dialog>
  </>
}
