# SakugaVault Mobile: final presentation

The COMP3074 final presentation as an interactive web page: a React app (Vite + Motion), one full-screen section per slide.

## Run it

```bash
npm install
npm run dev      # http://localhost:5173
npm run build    # static site in dist/, works from any GitHub Pages path
```

## Presenting

- Scroll, swipe, or press ↓ / ↑ / Space / Page Down to move between slides; Home and End jump to the first and last.
- The dots on the right jump to a slide; hover one to see its name.
- Each slide builds when it comes on screen and rebuilds every time you come back to it.
- Almost everything can be clicked or tapped: the phones on the title slide swap places, cards light up and show what is inside them, the episode pills work like the app's, the tablet sketch switches between phone and tablet, and the limitation cards flip.
- Animations follow the system's "reduce motion" setting.

## Where things are

- `src/components/kit.jsx`: the shared motion pieces (title wave, typing captions, pop from a pixel, unfold chain, water fill).
- `src/slides/`: one file per slide.
- `public/shots/`: app screenshots from the emulator.
