# Napper — Product Specification

## Overview

Napper is an Android application that transforms your phone into a wireless remote control for PCs, laptops, and media centers. It connects via Bluetooth LE (HID profile) or WiFi LAN, providing mouse control, media navigation, keyboard input, and presentation controls through a single-handed touch interface.

## Target Users

- **Presenters** — Control slides without standing at the laptop or buying a clicker.
- **Media consumers** — Couch-friendly remote for a home-theater PC.
- **Developers / power users** — Run scripts, trigger shortcuts, or use as a secondary input device.
- **Anyone with a phone and a computer** — No special hardware required.

## Personas

### Alex — The Presenter
Gives weekly standups and quarterly reviews. Needs to walk around the room while advancing slides. Has tried Bluetooth clickers but keeps losing them. Wants something that's always in their pocket.

### Jamie — The Couch Surfer
Watches movies and YouTube on a living-room PC. Wants to pause, adjust volume, and skip tracks without leaving the couch. Phone is already in hand — Napper just replaces the need for a separate remote.

### Sam — The Automation Tinkerer
Likes controlling their workstation from across the room. Wants to trigger custom shortcuts, run scripts, and occasionally move the mouse. Sees Napper as a general-purpose input tool, not just a remote.

## Functional Requirements

### FR-01: Connection Management
- **FR-01.1** — Scan for Bluetooth devices in pairing mode and allow the user to pair.
- **FR-01.2** — Auto-connect to the last-used device on app launch.
- **FR-01.3** — Reconnect automatically when the app returns to foreground.
- **FR-01.4** — Maintain a persistent list of known devices with names, transport type, and last-used timestamp.
- **FR-01.5** — Forget/unpair a device on user request.
- **FR-01.6** — Manual IP address entry for TCP/IP connections.

### FR-02: Mouse Control
- **FR-02.1** — Virtual joystick translates thumb position to relative mouse movement.
- **FR-02.2** — Joystick sensitivity is velocity-sensitive (small moves = precise, large moves = fast).
- **FR-02.3** — Single-tap joystick area → left-click.
- **FR-02.4** — Double-tap joystick → click-lock toggle (drag without holding).
- **FR-02.5** — Two-finger tap anywhere → right-click.
- **FR-02.6** — Two-finger vertical swipe → scroll.

### FR-03: D-Pad Navigation
- **FR-03.1** — Four directional buttons plus a central OK button.
- **FR-03.2** — D-Pad mode toggles between Media, Presentation, and Desktop modes.
- **FR-03.3** — Media mode: up/down = volume, left/right = prev/next track, OK = play/pause.
- **FR-03.4** — Presentation mode: up/down = page up/down, left/right = prev/next slide, OK = blank screen toggle.
- **FR-03.5** — Desktop mode: arrows = arrow keys, OK = Enter.
- **FR-03.6** — Long-press OK cycles through modes.

### FR-04: Keyboard Input
- **FR-04.1** — Slide-up keyboard panel from the bottom edge.
- **FR-04.2** — Sends keystrokes in real-time over TCP/IP.
- **FR-04.3** — Supports modifier keys (Ctrl, Alt, Shift, Meta) for shortcuts.

### FR-05: Presentation Mode
- **FR-05.1** — Full-screen simplified layout (large D-pad only, no joystick).
- **FR-05.2** — Tap screen to toggle blank/projector-off.
- **FR-05.3** — On-screen timer visible to the presenter.

### FR-06: Customization
- **FR-06.1** — Control layout editor: reposition and resize the joystick and D-pad.
- **FR-06.2** — Sensitivity slider for joystick acceleration curve.
- **FR-06.3** — Mode button assignment (which D-pad mode is the default).
- **FR-06.4** — Invert scroll direction option.

### FR-07: Non-Functional
- **FR-07.1** — App launches to the control surface in under 1 second.
- **FR-07.2** — Touch-to-event latency under 20ms on the device.
- **FR-07.3** — Battery impact minimal (BLE HID uses negligible power when idle).
- **FR-07.4** — Works offline (no internet permission required).
- **FR-07.5** — Screen stays on while connected (wakelock, user-configurable).

## Technical Constraints

- **Minimum Android SDK**: 28 (Android 9) — `BluetoothHidDevice` availability.
- **Target SDK**: 34 (Android 14).
- **UI Framework**: Jetpack Compose (Material 3).
- **Language**: Kotlin.
- **Architecture**: Single-activity, MVI with Compose navigation.
- **Build System**: Gradle with Kotlin DSL and version catalogs.

## Out of Scope (v1.0)

- iOS support (native HID profiles don't exist on iOS).
- Gamepad/controller emulation.
- File transfer.
- Remote desktop / screen mirroring.
- Voice control.
- Cloud sync of device list or settings.
