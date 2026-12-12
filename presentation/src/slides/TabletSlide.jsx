import { useState } from 'react'
import { LayoutGroup, motion } from 'motion/react'
import { FiColumns, FiGrid, FiPlay, FiSmartphone, FiTablet } from 'react-icons/fi'
import { GO, Eyebrow, FromLeft, Pop, WaveTitle, useSlide } from '../components/kit.jsx'
import { IconBadge } from '../components/Card.jsx'

const POINTS = [
  { icon: FiColumns, head: 'Details beside the player', body: 'The title page uses the width instead of scrolling' },
  { icon: FiGrid, head: 'More per row', body: 'Wider Home hero and a 4-column search grid' },
  { icon: FiSmartphone, head: 'Phones unchanged', body: 'Tablet layouts live in res/layout-sw600dp' },
]
const spring = { type: 'spring', stiffness: 170, damping: 22 }

// A sketch of the title page that morphs between the phone and tablet layouts.
function Wireframe() {
  const { on } = useSlide()
  const [tablet, setTablet] = useState(true)
  const block = (i) => ({
    initial: false,
    animate: on ? { scale: 1, opacity: 1 } : { scale: 0.004, opacity: 0 },
    transition: on ? { ...spring, delay: 0.9 + i * 0.12 } : { duration: 0.15 },
  })
  return (
    <div className="wf-wrap">
      <div className="seg" role="group" aria-label="Layout">
        {[['Phone', false, FiSmartphone], ['Tablet', true, FiTablet]].map(([name, val, Icon]) => (
          <button key={name} type="button" className={tablet === val ? 'on' : ''} onClick={() => setTablet(val)} aria-pressed={tablet === val}>
            {tablet === val && <motion.span layoutId="seg-bg" className="seg-bg" transition={{ duration: 0.5, ease: GO }} />}
            <Icon /> <span>{name}</span>
          </button>
        ))}
      </div>
      <Pop delay={0.55} className="wf-pop">
        <LayoutGroup>
          <motion.div layout transition={spring} className={`wf ${tablet ? 'tablet' : 'phone'}`}>
            <motion.div layout transition={spring} className="wf-player" {...block(0)}><FiPlay /></motion.div>
            <motion.div layout transition={spring} className="wf-details" {...block(1)}>
              <b>Naruto</b>
              <i /><i /><i /><i className="short" />
              <span className="pill pill-static mini">Add to Watchlist</span>
            </motion.div>
            <motion.div layout transition={spring} className="wf-eps" {...block(2)}>
              <span className="pill pill-static mini hot">EP 1–50</span>
              <span className="pill pill-static mini">EP 51–100</span>
              <div className="wf-cells">{Array.from({ length: tablet ? 8 : 6 }, (_, i) => <motion.u layout key={i} />)}</div>
            </motion.div>
          </motion.div>
        </LayoutGroup>
      </Pop>
      <p className="muted center small">{tablet ? 'sw600dp: details beside the player' : 'Phone: one column'} · tap to switch</p>
    </div>
  )
}

export default function TabletSlide() {
  return (
    <>
      <Eyebrow>Tablet</Eyebrow>
      <WaveTitle text="Layouts for tablets" />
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
        </div>
        <Wireframe />
      </div>
    </>
  )
}
