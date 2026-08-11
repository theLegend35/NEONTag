# NEON Tag

Two-player tag on one keyboard. Magenta vs Cyan, neon colors, 120-second rounds.

I originally built this as a Swing mess-around project and cleaned it up later so movement, pause, and scoring actually behave.

## Controls

| Player | Move |
|--------|------|
| Magenta | Arrow keys |
| Cyan | WASD |

- **Tagger** is bigger and slightly faster
- Tag someone → roles swap, both get tossed to random spots
- **Esc** toggles borderless fullscreen
- HUD: Exit, Randomize, Pause, Help

## Run

```bash
javac NEONTag.java
java NEONTag
```

Needs a normal desktop Java install (uses Swing).

## How you win

When the timer hits zero, whoever got more successful tags wins. Ties are ties.

Made by Dhruv Vinesh.
