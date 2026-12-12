import { useState } from 'react'
import { motion } from 'motion/react'
import { FiGlobe, FiServer, FiSmartphone } from 'react-icons/fi'
import { GO, Eyebrow, FromLeft, Pop, Typewriter, WaveTitle, useSlide } from '../components/kit.jsx'
import { Card, IconBadge } from '../components/Card.jsx'

const FRONTS = [
  { id: 'web', icon: FiGlobe, name: 'Website', sub: 'React', note: 'The original front end. Unchanged by this project.' },
  { id: 'app', icon: FiSmartphone, name: 'Android app', sub: 'Java, this project', note: 'A second front end: same endpoints, same accounts.' },
]
const SHARED = ['Accounts and sign-in', 'Watch history and progress', 'Comments', 'The catalog and search']

function Wire({ lit, delay, flip }) {
  const { on } = useSlide()
  const d = flip ? 'M0 70 C 60 70, 70 10, 130 10' : 'M0 10 C 60 10, 70 70, 130 70'
  return (
    <svg className="wire" viewBox="0 0 130 80" preserveAspectRatio="none" aria-hidden="true">
      <motion.path d={d} className="wire-base" initial={false} animate={{ pathLength: on ? 1 : 0 }} transition={{ duration: 0.7, ease: GO, delay: on ? delay : 0 }} />
      <motion.path d={d} className="wire-lit" initial={false} animate={{ pathLength: lit && on ? 1 : 0, opacity: lit && on ? 1 : 0 }} transition={{ duration: 0.6, ease: GO }} />
      {lit && on && (
        <motion.circle r="4" className="wire-dot" initial={{ offsetDistance: '0%' }} animate={{ offsetDistance: '100%' }}
          transition={{ duration: 1.4, ease: 'easeInOut', repeat: Infinity, repeatDelay: 0.3 }} style={{ offsetPath: `path("${d}")` }} />
      )}
    </svg>
  )
}

export default function IdeaSlide() {
  const { on } = useSlide()
  const [picked, setPicked] = useState('app')
  const front = FRONTS.find((f) => f.id === picked)
  return (
    <>
      <Eyebrow>The idea</Eyebrow>
      <WaveTitle text="One account, two front ends" />
      <div className="idea">
        <div className="idea-fronts">
          {FRONTS.map((f, i) => (
            <motion.div key={f.id} initial={false}
              // the two front ends flow out of the API card
              animate={on ? { x: 0, opacity: 1, scale: 1 } : { x: '120%', opacity: 0, scale: 0.6 }}
              transition={{ duration: 0.8, ease: GO, delay: on ? 0.75 + i * 0.18 : 0 }}>
              <Card selected={picked === f.id} onSelect={() => setPicked(f.id)} className="row-card">
                <IconBadge icon={f.icon} />
                <span>
                  <strong>{f.name}</strong>
                  <small>{f.sub}</small>
                </span>
              </Card>
            </motion.div>
          ))}
        </div>
        <div className="idea-wires">
          <Wire lit={picked === 'web'} delay={1.2} />
          <Wire lit={picked === 'app'} delay={1.35} flip />
        </div>
        <Pop delay={0.35} className="idea-api">
          <Card selected={!!picked} onSelect={() => setPicked(picked === 'web' ? 'app' : 'web')} className="api-card">
            <IconBadge icon={FiServer} size={52} />
            <strong>ASP.NET Core API</strong>
            <small>Tap a front end, or here to switch</small>
          </Card>
        </Pop>
        <div className="idea-shared">
          <FromLeft as="h3" delay={1.4} className="accent-head">Shared with the website</FromLeft>
          <ul className="ticks">
            {SHARED.map((s, i) => (
              <FromLeft as="li" key={s} delay={1.55 + i * 0.12} whileHover={{ x: 6, color: '#FFC774' }}>{s}</FromLeft>
            ))}
          </ul>
        </div>
      </div>
      <Typewriter key={picked} className="note" delay={on ? 0.2 : 0} text={`${front.name}: ${front.note}`} as="p" />
    </>
  )
}
