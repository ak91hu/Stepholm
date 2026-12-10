# 0003 – TracePlayer időzítése: 0,28 s-os lépésanimáció + 0,6 s narrációs szünet

Dátum: 2026-12-09 · Story: S1-11 · Állapot: elfogadva

## Ellentmondás
- S1-11: „alap 0,35 s/lépés, sebesség 0,25×–4×”.
- Spec 9.5 tokenek: `motion.step.ms = 280`, `ease = [0.2, 0, 0, 1]`; S06: „a lépés lejátszódik 0,28 s alatt”.
- Spec S05 (Megfigyelés): „minden lépés után 0,6 s szünet a narrációnak”.

## Döntés (a spec az irányadó)
- Egy lépés animációja `tokens.motion.step.ms` (0,28 s) a `motion.ease` görbével.
- Automatikus lejátszásban minden lépés után 0,6 s szünet (`TracePlayer.NARRATION_PAUSE`), hogy a felirat
  olvasható legyen; 1×-en így ≈ 0,88 s jut egy lépésre.
- A sebesség (0,25× · 0,5× · 1× · 2× · 4×, `+`/`−`) az animációt és a szünetet is skálázza.
- Jóslás: helyes válasz után 1,6 s visszajelzés, majd a lépés lejátszódik; hibás válasznál 200 ms múlva a
  tévhit-kártya, Enterre a helyes lépés 0,5×-ös sebességgel (S07).

A 0,35 s-os story-érték így nem a lépésanimáció hossza; a tényleges értékek a tokenfájlból jönnek.
