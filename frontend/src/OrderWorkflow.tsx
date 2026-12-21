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
  const steps=project.orderSteps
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
      </div>:<p>Create order #1, replace its lines, mark it as shipped and delete it. Read each change back to verify the stored data.</p>}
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
            <code>{project.scenarios[i].source}</code>
            {step.body&&<><h3>Request body</h3><pre>{step.body}</pre></>}
            {finding&&<>
              <p>Schema {finding.schema} · {(finding.micros/1000).toFixed(2)} ms</p>
              {finding.body&&<><h3>Response body</h3><pre>{finding.body}</pre></>}
            </>}
          </div>
        </details>
      })}
      {run&&<button className="plain" onClick={reset}>Back to request sequence</button>}
    </section>
    <dialog className="order-review" ref={dialog} aria-labelledby="review-title"
      onCancel={event=>{event.preventDefault();decide(false)}}>
      <div className="card form">
        <h2 id="review-title"><ShieldCheck/> Approve one local run?</h2>
        <p>These requests will change and delete synthetic order #1 on a fresh local server. The server shuts down after the run. No external API is contacted.</p>
        {steps.filter(step=>step.method!=='GET').map(step=>
          <div className="order-write" key={step.method}>
            <em className={step.method}>{step.method}</em> <code>{step.path}</code>
            {step.body&&<code>{step.body}</code>}
          </div>)}
        <p>Four GET requests verify the changes. Approval expires in two minutes.</p>
        <div className="actions">
          <button onClick={()=>decide(false)}>Cancel</button>
          <button className="primary" onClick={()=>decide(true)}>Approve and run</button>
        </div>
      </div>
    </dialog>
  </>
}
