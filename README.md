# Napper

**Do nothing, control everything.**

Napper turns your Android phone into a wireless remote control for your PC and other devices over Bluetooth or WiFi. A minimalist fingertip controller — virtual joystick for mouse control, D-pad for navigation, and media controls — all in one hand.

## Features

- **Virtual Joystick** — Flick your thumb to move the mouse cursor. Speed-sensitive: small nudges for precision, long swipes for fast traversal.
- **D-Pad + OK** — Navigate slides, menus, and lists with tactile directional buttons and a central select button.
- **Media Controls** — Play/pause, next/prev track, volume up/down.
- **Dual Transport** — Connect over Bluetooth (direct, low-latency) or WiFi (LAN, no pairing needed).
- **Keyboard Input** — Send keystrokes for text entry, shortcuts, or commands.
- **Presentation Mode** — Full-screen D-pad with page up/down and blank-screen toggle.
- **Customizable Layout** — Rearrange or resize controls to suit your grip.
- **Quick Launch** — Auto-connect to last device on open. Floating launcher shortcut available.

## Architecture

Napper uses a client-server model:

- **Client** (Android app) — Sends input events over the chosen transport.
- **Server** (PC host daemon) — Receives events and translates them into system input (mouse move, click, key press).

See [DESIGN.md](DESIGN.md) for the full architecture breakdown and [SPEC.md](SPEC.md) for the feature specification.

## Getting Started

> **Coming soon.** The project is in early development.

## License

MIT
