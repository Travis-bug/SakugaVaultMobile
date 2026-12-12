import { useState } from 'react'
import { motion } from 'motion/react'
import { FiRefreshCw, FiUser, FiWifi, FiWifiOff } from 'react-icons/fi'
import { Eyebrow, FromLeft, Liquid, SlideCtx, Typewriter, WaveTitle, chainEnd, chainMotion, useChainStep, useSlide } from '../components/kit.jsx'
import { Card, IconBadge } from '../components/Card.jsx'

const POINTS = [
  { icon: FiWifiOff, head: 'Home and Profile from a saved copy', body: 'Saved in Room and shown with a "Showing saved copy" banner' },
  { icon: FiUser, head: 'Saved per account', body: 'Signing out clears the saved copies' },
  { icon: FiRefreshCw, head: 'Progress is never lost', body: 'Failed saves are queued with WorkManager and sent when the connection returns' },
]
const FLOW = [
  { t: 'Save fails offline', why: 'ProgressSyncWorker is handed the episode, position and account.' },
  { t: 'Queued in WorkManager', why: 'The work waits for a network constraint, even if the app is closed.' },
  { t: 'Connection returns', why: 'Android runs the worker as soon as the device is back online.' },
  { t: 'Sent to your account', why: 'Only for the account that recorded it; the website shows the progress.' },
]
const START = 0.6
const STEP = 0.28

function SyncFlow() {
  const { on } = useSlide()
  const [refs, step] = useChainStep(FLOW.length, 'y')
  const [picked, setPicked] = useState(null)
  const flowAt = chainEnd(FLOW.length, START, STEP, false) + 0.1
  return (
    <div className="flow">
      {FLOW.map((f, k) => {
        const m = chainMotion({ k, n: FLOW.length, step, on, axis: 'y', start: START, stepDur: STEP })
        return (
          <motion.div key={f.t} ref={(el) => (refs.current[k] = el)} className="flow-item" style={{ zIndex: FLOW.length - k }} initial={false} {...m}>
            <Card selected={picked === k} onSelect={() => setPicked(picked === k ? null : k)} liquid={flowAt + k * 0.42} liquidDir="right" className={`flow-card ${k === FLOW.length - 1 ? 'last' : ''}`}>
              <span className="flow-n">{k + 1}</span>{f.t}
            </Card>
            {k < FLOW.length - 1 && <span className="pipe short" aria-hidden="true"><Liquid delay={flowAt + k * 0.42 + 0.3} settle={0.9} /></span>}
          </motion.div>
        )
      })}
      <div className="detail">
        {picked !== null && <Typewriter key={picked} as="p" speed={14} text={FLOW[picked].why} />}
      </div>
    </div>
  )
}

export default function OfflineSlide() {
  const ctx = useSlide()
  const [run, setRun] = useState(true)
  const [offline, setOffline] = useState(true)
  const replay = () => {
    setOffline((o) => !o)
    setRun(false)
    setTimeout(() => setRun(true), 260)
  }
  return (
    <>
      <Eyebrow>Offline mode</Eyebrow>
      <WaveTitle text="Keeps working without a connection" />
      <div className="two-col">
        <div className="points">
          {POINTS.map((p, i) => (
            <FromLeft key={p.head} delay={0.5 + i * 0.16} className="point" whileHover={{ x: 6 }}>
              <IconBadge icon={p.icon} />
              <span>
                <strong>{p.head}</strong>
                <span className="muted">{p.body}</span>
              </span>
            </FromLeft>
          ))}
          <FromLeft delay={1.1}>
            <motion.button type="button" className="toggle" onClick={replay} whileTap={{ scale: 0.95 }} whileHover={{ scale: 1.03 }}>
              {offline ? <FiWifiOff /> : <FiWifi />}
              <span>{offline ? 'Offline — tap to replay the sync' : 'Online — tap to replay the sync'}</span>
            </motion.button>
          </FromLeft>
        </div>
        <SlideCtx.Provider value={{ ...ctx, on: ctx.on && run }}>
          <SyncFlow />
        </SlideCtx.Provider>
      </div>
    </>
  )
}
