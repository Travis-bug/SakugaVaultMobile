import { motion } from 'motion/react'
import { GO, Liquid } from './kit.jsx'

const IDLE = { backgroundColor: '#1A2130', borderColor: 'rgba(255,255,255,0.10)' }
const PICKED = { backgroundColor: '#172238', borderColor: 'rgba(76, 141, 255,0.75)' }

// A clickable card. Its colour change is "fast to go, slow to arrive".
// liquid: { delay, duration } for the water flowing down it, or null for none.
export function Card({ selected = false, onSelect, liquid = null, className = '', children, ...rest }) {
  return (
    <motion.button
      type="button"
      className={`card ${selected ? 'is-picked' : ''} ${className}`}
      aria-pressed={selected}
      onClick={onSelect}
      initial={false}
      animate={selected ? PICKED : IDLE}
      whileHover={{ y: -3, boxShadow: '0 16px 36px -20px rgba(76, 141, 255,0.22)' }}
      whileTap={{ scale: 0.97 }}
      transition={{ duration: 0.65, ease: GO }}
      {...rest}
    >
      {liquid !== null && <Liquid {...liquid} />}
      <span className="card-body">{children}</span>
    </motion.button>
  )
}

export function IconBadge({ icon: Icon, size = 44 }) {
  return (
    <span className="badge" style={{ width: size, height: size }} aria-hidden="true">
      <Icon size={size * 0.46} />
    </span>
  )
}
