<p align="center">
  <a href="https://ak91hu.github.io/Stepholm/"><img src="docs/media/banner.jpg" alt="Stepholm: a freight yard at night with numbered containers waiting to be sorted" width="100%"></a>
</p>

<p align="center">
  <a href="https://ak91hu.github.io/Stepholm/"><img src="https://img.shields.io/badge/play-in%20your%20browser-f2b544?style=for-the-badge&labelColor=14110d" alt="Play in your browser"></a>
</p>

<p align="center">
  <a href="https://github.com/ak91hu/Stepholm/actions/workflows/pages.yml"><img src="https://github.com/ak91hu/Stepholm/actions/workflows/pages.yml/badge.svg" alt="Web build"></a>
  <img src="https://img.shields.io/badge/topics-30%20of%2047%20playable-2f8f6b" alt="30 of 47 topics playable">
  <img src="https://img.shields.io/badge/languages-English%20%7C%20Hungarian-4a6fa5" alt="English and Hungarian">
  <img src="https://img.shields.io/badge/works-offline-5c6b7a" alt="Works offline">
  <img src="https://img.shields.io/badge/ads%20%26%20tracking-none-5c6b7a" alt="No ads, no tracking">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-17-e76f00?logo=openjdk&logoColor=white" alt="Java 17">
  <img src="https://img.shields.io/badge/libGDX-1.14.2-d0312d" alt="libGDX 1.14.2">
  <img src="https://img.shields.io/badge/gdx--teavm-1.6.2-6f4e9c" alt="gdx-teavm 1.6.2">
  <img src="https://img.shields.io/badge/Blender-5.0.1-e87d0d?logo=blender&logoColor=white" alt="Blender 5.0.1">
  <img src="https://img.shields.io/badge/Gradle-9-02303a?logo=gradle&logoColor=white" alt="Gradle 9">
</p>

# Stepholm

**A city where every building runs on an algorithm, and you take it one step at a time.**

Sort a freight train with a crane. Answer calls in order of priority. Rewire a linked list between warehouse shelves.
Drop letters into the pigeonholes of a hash table. Rotate the branches of a red-black tree. Stepholm teaches algorithms and data structures in a photorealistic
world, and it never just tells you the answer: you watch a step, you predict the next one, and then you carry it out
yourself.

### [Play it now](https://ak91hu.github.io/Stepholm/) &nbsp;·&nbsp; nothing to install, no account

![The marshalling yard at dusk](docs/media/scene-yard-dusk.jpg)

## The city

Every scene is modelled in code and path-traced with Blender Cycles. The light changes with your progress, from a
misty dawn to a rainy night.

| Dispatch Centre: heaps, priority queues, selection | Warehouse District: stacks, queues, lists, trees |
|---|---|
| ![The call board of the Dispatch Centre](docs/media/scene-dispatch.jpg) | ![The shelves of the Warehouse District](docs/media/scene-warehouse.jpg) |
| **Post Office: hash tables and collisions** | **Marshalling Yard: every sorting algorithm** |
| ![The pigeonholes of the Post Office](docs/media/scene-post.jpg) | ![The Marshalling Yard on a rainy night](docs/media/scene-yard-night.jpg) |

Four more sectors are under construction: the Archive, the Drafting Office, the Signal Tower and the Vault.
On the map they wait under glass domes, behind a padlock.

## How you learn

| | |
|---|---|
| ![Predict mode: the player chooses the next step of insertion sort](docs/media/screen-predict.jpg) | **Predict the next step.** The run stops at every decision. A wrong answer is never random: it is the real step of a faulty algorithm, and the game shows you which misconception leads there. |
| ![A doubly linked list with its pointers and its arrays](docs/media/screen-list.jpg) | **See what the machine sees.** Pseudocode, pointers, arrays and counters move together, for every single step. |
| ![Challenge mode with a budget of operations](docs/media/screen-challenge.jpg) | **Work within a budget.** In Challenge mode you run the algorithm yourself, and each comparison, read and write costs you. |
| ![The sector map](docs/media/screen-map.jpg) | **Climb at your own pace.** Observe, predict, complete, execute, then practise without end on tasks matched to your level. Forgotten topics return just before they fade. |

There is more behind the main menu: a daily plan, an endless shift of mixed tasks, a weekly challenge, a theory quiz, a
growth-rate lab, and the Puzzle Workshop, where you solve two-part programming puzzles with your own code, in any
language.

No ads, no loot boxes, no energy bars, no time pressure while you learn, and no penalty for a day off. All music and
sound is synthesised by this repository as well.

## What is playable

| Sector | Topics | Status |
|---|---|---|
| Marshalling Yard | Efficiency, growth of functions, insertion, merge, heap, quick, counting, radix and bucket sort | Playable |
| Dispatch Centre | Priority queues, minimum and maximum, randomized selection | Playable |
| Warehouse District | Dynamic sets, stacks, queues, linked lists, objects in arrays, rooted trees | Playable |
| Post Office | Direct addressing, chaining, hash functions, open addressing, double hashing | Playable |
| Forest | Binary search trees, red-black trees, order-statistic and interval trees | Playable |
| Archive | B-trees | Locked |
| Drafting Office | Dynamic programming, greedy algorithms, approximation | Locked |
| Signal Tower | String matching | Locked |
| Vault | Public-key cryptography and its number theory | Locked |

Of the twelve workshop puzzles, seven are open. The mock exam and the mastery trials are still locked.

## Controls

Everything works with touch or mouse. On a keyboard:

| Where | Keys | Action |
|---|---|---|
| Menus | Up / Down, Enter, Esc | choose, start, go back |
| Sector map | arrows, Enter, Page Up / Page Down | sector and level, start, change topic |
| Sector map | T, L | topic details, lab |
| Level | Space, Left / Right, + / −, R | play or pause, step, speed, restart |
| Predict and quiz | 1–4, H, Enter | answer, hint, continue |

## Run it yourself

You need JDK 17 or newer; Gradle downloads its own toolchain.

```bash
./gradlew :lwjgl3:run                          # desktop build for development
./gradlew :web:webDist                         # browser build, in web/build/dist/webapp
./gradlew check                                # tests, architecture rules, coverage, spelling
```

The spelling check in `check` needs Python 3.11+ in a local environment:

```bash
python -m venv .venv-i18n
.venv-i18n/bin/python -m pip install spylls    # Windows: .venv-i18n\Scripts\python
```

<details>
<summary><b>Screenshots and gates</b></summary>

The probe renders one screen, saves it, and measures the contrast of every text on it against the real background.

```bash
./gradlew :lwjgl3:run --args="--probe=level-predict --lang=en --out=build/level-predict.png"
./gradlew :lwjgl3:run --args="--probe=smoke --out=build/smoke.png"   # plays every level by touch
./gradlew :core:puzzleGate                     # 10 000 seeds for every workshop puzzle
./gradlew sprintGate -Psprint=4
```

Options: `--probe=<screen>`, `--out=<png>`, `--lang=<en|hu>`, `--size=<width>x<height>`, `--frames=<n>`, `--pseudo`. The
screens are listed in `CodeWorldGame.openProbe`.

</details>

<details>
<summary><b>Regenerating images, sound and the logo</b></summary>

No binary asset is edited by hand. Images come from `tools/art` (Blender 5.0.1 as a Python module), sound from
`tools/audio` (numpy, scipy, ffmpeg), interface sounds from the `core` module.

```bash
python tools/art/logo.py                       # logo, favicon, app icons, banner
python tools/audio/build_sectors.py build/audio --only 5
python tools/audio/build_sectors.py build/audio --publish assets/audio
./gradlew :core:generateSfx
```

</details>

## How it works

Every algorithm runs once, in pure Java, and records a deterministic trace. The screen replays that trace and never runs
an algorithm in a frame; the judge compares each of your moves with the next recorded step. The same seed always gives
the same input, the same trace and the same task.

```
core/      pure Java, no libGDX: algorithms and traces, game rules, learning model, texts, puzzles
gdx/       rendering, screens, input, interface
web/       browser launcher and loader (TeaVM)
android/   Android launcher
lwjgl3/    desktop launcher for development
tools/     art, audio, fonts, languages, puzzles, checks
assets/    generated images, sound and fonts
docs/      specification, decisions, sprint reviews
```

Every push to `main` builds the browser version and publishes it on GitHub Pages.

## Credits

Fonts: Barlow, Barlow Condensed, Saira Stencil One, Space Mono and Inter (SIL Open Font License 1.1), DejaVu Sans Mono
(Bitstream Vera / DejaVu licence); the licence texts
are in `assets/fonts/`. All images, music and sounds are generated by this repository.
