# Napper — Design Document

## Philosophy

> Do nothing, control everything.

Napper is built around a single idea: **your phone should disappear into your hand.** No tapping through menus, no staring at a screen to find the right button. The app launches to a live control surface — your thumb finds the joystick, your fingers rest on the D-pad. It feels like an extension of the device you're controlling, not a separate thing you have to operate.

## System Architecture

```
┌─────────────────────────┐         ┌──────────────────────────────┐
│   Android App (Client)  │         │   PC Host Daemon (Server)    │
│                         │ ◄──────►│                              │
│  ┌───────────────────┐  │  BLE or │  ┌────────────────────────┐  │
│  │  Input Surface    │  │  TCP/IP │  │  Event Interpreter    │  │
│  │  (Jetpack Compose) │  │         │  │                      │  │
│  ├───────────────────┤  │         │  ├────────────────────────┤  │
│  │  Gesture Engine   │  │         │  │  Input Emitter        │  │
│  ├───────────────────┤  │         │  │  (mouse/keyboard API) │  │
│  │  Transport Layer  │  │         │  └────────────────────────┘  │
│  └───────────────────┘  │         └──────────────────────────────┘
└─────────────────────────┘
```

### Transport Layer

Supports two protocols. The app picks the best available, falling back gracefully:

| Protocol | Latency | Range | Pairing | Use Case |
|----------|---------|-------|---------|----------|
| **BLE HID** (Bluetooth Low Energy Human Interface Device) | ~5-15ms | ~10m | Once | Mouse control, media keys — feels native |
| **TCP/IP** (WiFi LAN) | ~1-5ms | Full network | None | Keyboard input, shortcuts, presentation |

**BLE HID** is the primary transport. The phone pairs with the host like a Bluetooth mouse/keyboard would. No server daemon needed — the host OS handles HID natively. Leanest path, lowest power.

**TCP/IP** is the secondary transport. A lightweight daemon on the host listens for JSON commands over a local port. Use this when Bluetooth isn't available or you need keyboard input (BLE HID keyboard support is device-dependent and slow to pair).

### Input Surface

The input surface occupies the full screen in landscape orientation. No chrome, no status bar — just controls.

#### Virtual Joystick (left side, thumb zone)

A zero-position joystick (spring-loaded to center). The gesture engine translates displacement into mouse movement:

- **Small nudge** (< 20% radius) → fine cursor movement (1:1 ratio)
- **Medium swipe** (20-60% radius) → accelerated movement (1:3 ratio)
- **Large flick** (> 60% radius) → rapid movement (1:8 ratio, with easing)

Double-tap the joystick to toggle **click-lock** (drag without holding).

#### D-Pad (right side, thumb zone)

Four directional buttons with a central **OK** button. Context-dependent behavior:

| Mode | Up/Down | Left/Right | OK |
|------|---------|------------|----|
| **Default** | Volume up/down | Prev/next track | Play/pause |
| **Presentation** | Page up/down | Prev/next slide | Toggle blank screen |
| **Desktop** | Arrow keys | Arrow keys | Enter |

Mode is toggled by a long-press of OK, or detected automatically from the connected host's active window.

#### Gesture Additions (whole screen)

- **Two-finger tap** → right-click
- **Two-finger swipe up/down** → scroll
- **Three-finger swipe left/right** → alt+tab / app switch
- **Edge swipe from left** → back (ESC)

### Gesture Engine

The gesture engine processes raw touch input through a pipeline:

1. **Filter** — Debounce jitter, smooth noisy samples (1€ filter).
2. **Classify** — Determine gesture type: joystick movement, d-pad press, multi-touch gesture.
3. **Map** — Translate gesture to abstract event (e.g., `MOUSE_MOVE(dx=40, dy=-12)`).
4. **Serialize** — Serialize event for transport.

### Connection Flow

1. App opens → scans for paired BLE hosts or discovers daemons via mDNS (TCP/IP).
2. If a known device is found, auto-connect. If multiple, show the list sorted by last-used.
3. If no known device, show a pairing/discovery screen.
4. Connection state is persistent. Reconnection is automatic on app foreground.

### State Management

The Android app uses a unidirectional data flow (MVI):

```
User Input → Intent → Reducer → State → UI
                  ↑                │
                  └── Effects ─────┘
```

- **State** — Connection status, active mode, paired devices, joystick calibration.
- **Intents** — Touch events, mode switch, connect/disconnect, settings changes.
- **Effects** — Transport send, haptic feedback, Bluetooth scanning, mDNS queries.

## Implementation Plan

### Phase 1 — TCP/IP MVP
- Host daemon (Rust or Python) — receives JSON events, emits mouse/keyboard input.
- Android transport layer — TCP socket, JSON serialization.
- Basic input surface — joystick + D-pad + one mode.
- Connection screen — manual IP entry + scan.

### Phase 2 — BLE HID
- Android BLE HID profile implementation (or use Android's `BluetoothHidDevice` API on API 28+).
- Pairing flow.
- Fallback to TCP/IP when BLE is unavailable.

### Phase 3 — Polish
- Auto-discovery (mDNS/Bonjour).
- Gesture customization.
- Presentation mode.
- Haptic feedback.
- Floating launcher shortcut.
- Widget for quick start.

## Key Design Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| UI framework | Jetpack Compose | Modern, declarative, animation-friendly |
| Transport | BLE HID + TCP/IP | BLE for mouse/media, TCP/IP for keyboard |
| Gesture filtering | 1€ filter | Low-latency, adaptive to sampling rate |
| State management | MVI with StateFlow | Predictable, testable, Compose-friendly |
| Host daemon language | Rust or Python | Rust for perf/size, Python for quick iteration |
| Serialization | FlatBuffers (BLE) / JSON (TCP) | Compact binary for BLE, debuggable text for TCP |
