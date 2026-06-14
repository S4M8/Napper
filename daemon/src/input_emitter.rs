use crate::protocol::ClientMessage;
use std::os::unix::io::AsRawFd;

pub trait InputEmitter: Send {
    fn handle(&mut self, event: &ClientMessage);
}

pub struct StubEmitter;

impl InputEmitter for StubEmitter {
    fn handle(&mut self, event: &ClientMessage) {
        match event {
            ClientMessage::MouseMove { dx, dy } => {
                println!("  [stub] mouse_move(dx={dx}, dy={dy})");
            }
            ClientMessage::MouseClick { button, action } => {
                println!("  [stub] mouse_click(button={button}, action={action})");
            }
            ClientMessage::MouseScroll { delta, horizontal } => {
                let h = horizontal.unwrap_or(false);
                println!("  [stub] mouse_scroll(delta={delta}, horizontal={h})");
            }
            ClientMessage::KeyPress { key, modifiers } => {
                let mods = if modifiers.is_empty() {
                    String::new()
                } else {
                    format!(" modifiers={}", modifiers.join("+"))
                };
                println!("  [stub] key_press(key={key}{mods})");
            }
            ClientMessage::KeyHold { key, modifiers } => {
                let mods = if modifiers.is_empty() {
                    String::new()
                } else {
                    format!(" modifiers={}", modifiers.join("+"))
                };
                println!("  [stub] key_hold(key={key}{mods})");
            }
            ClientMessage::KeyRelease { key } => {
                println!("  [stub] key_release(key={key})");
            }
            ClientMessage::MediaAction { action } => {
                println!("  [stub] media_action(action={action})");
            }
            ClientMessage::Command { name, args } => {
                println!("  [stub] command(name={name}, args={})", args.join(" "));
            }
            _ => {}
        }
    }
}

// Event types
const EV_KEY: u16 = 0x01;
const EV_REL: u16 = 0x02;
const EV_SYN: u16 = 0x00;

// Relative axes
const REL_X: u16 = 0x00;
const REL_Y: u16 = 0x01;
const REL_WHEEL: u16 = 0x08;
const REL_HWHEEL: u16 = 0x06;

// Mouse buttons
const BTN_LEFT: u16 = 0x110;
const BTN_RIGHT: u16 = 0x111;
const BTN_MIDDLE: u16 = 0x112;

// Key codes
const KEY_A: u16 = 30;
const KEY_B: u16 = 48;
const KEY_ENTER: u16 = 28;
const KEY_TAB: u16 = 15;
const KEY_SPACE: u16 = 57;
const KEY_BACKSPACE: u16 = 14;
const KEY_DELETE: u16 = 111;
const KEY_ESC: u16 = 1;
const KEY_UP: u16 = 103;
const KEY_DOWN: u16 = 108;
const KEY_LEFT: u16 = 105;
const KEY_RIGHT: u16 = 106;
const KEY_PAGEUP: u16 = 104;
const KEY_PAGEDOWN: u16 = 109;
const KEY_HOME: u16 = 102;
const KEY_END: u16 = 107;
const KEY_INSERT: u16 = 110;
const KEY_CAPSLOCK: u16 = 58;
const KEY_NUMLOCK: u16 = 69;
const KEY_SCROLLLOCK: u16 = 70;
const KEY_LEFTCTRL: u16 = 29;
const KEY_LEFTSHIFT: u16 = 42;
const KEY_LEFTALT: u16 = 56;
const KEY_LEFTMETA: u16 = 125;
const KEY_VOLUMEUP: u16 = 115;
const KEY_VOLUMEDOWN: u16 = 114;
const KEY_PLAYPAUSE: u16 = 164;
const KEY_NEXTSONG: u16 = 163;
const KEY_PREVIOUSSONG: u16 = 165;
const KEY_MUTE: u16 = 113;
const KEY_STOP: u16 = 166;

// Bus types
const BUS_USB: u16 = 3;

// uinput ioctl numbers
const UI_SET_EVBIT: libc::c_ulong = 0x40045564;
const UI_SET_KEYBIT: libc::c_ulong = 0x40045565;
const UI_SET_RELBIT: libc::c_ulong = 0x40045566;
const UI_DEV_CREATE: libc::c_ulong = 0x00005501;
const UI_DEV_DESTROY: libc::c_ulong = 0x00005502;

fn str_to_keycode(key: &str) -> Option<u16> {
    let b = key.as_bytes();
    if b.len() == 1 {
        let c = b[0];
        if c.is_ascii_lowercase() {
            return Some((c - b'a') as u16 + KEY_A);
        }
        if c.is_ascii_uppercase() {
            return Some((c - b'A') as u16 + KEY_A);
        }
        if c.is_ascii_digit() {
            return Some((c - b'0') as u16 + 2);
        }
    }
    match key {
        "Enter" => Some(KEY_ENTER),
        "Tab" => Some(KEY_TAB),
        "Space" => Some(KEY_SPACE),
        "Backspace" => Some(KEY_BACKSPACE),
        "Delete" => Some(KEY_DELETE),
        "Escape" => Some(KEY_ESC),
        "ArrowUp" => Some(KEY_UP),
        "ArrowDown" => Some(KEY_DOWN),
        "ArrowLeft" => Some(KEY_LEFT),
        "ArrowRight" => Some(KEY_RIGHT),
        "PageUp" => Some(KEY_PAGEUP),
        "PageDown" => Some(KEY_PAGEDOWN),
        "Home" => Some(KEY_HOME),
        "End" => Some(KEY_END),
        "Insert" => Some(KEY_INSERT),
        "CapsLock" => Some(KEY_CAPSLOCK),
        "NumLock" => Some(KEY_NUMLOCK),
        "ScrollLock" => Some(KEY_SCROLLLOCK),
        "F1" => Some(59),
        "F2" => Some(60),
        "F3" => Some(61),
        "F4" => Some(62),
        "F5" => Some(63),
        "F6" => Some(64),
        "F7" => Some(65),
        "F8" => Some(66),
        "F9" => Some(67),
        "F10" => Some(68),
        "F11" => Some(87),
        "F12" => Some(88),
        _ => None,
    }
}

fn str_to_modifier(modifier: &str) -> Option<u16> {
    match modifier {
        "Ctrl" => Some(KEY_LEFTCTRL),
        "Alt" => Some(KEY_LEFTALT),
        "Shift" => Some(KEY_LEFTSHIFT),
        "Meta" => Some(KEY_LEFTMETA),
        _ => None,
    }
}

fn media_action(action: &str) -> Option<u16> {
    match action {
        "vol_up" => Some(KEY_VOLUMEUP),
        "vol_down" => Some(KEY_VOLUMEDOWN),
        "play_pause" => Some(KEY_PLAYPAUSE),
        "next" => Some(KEY_NEXTSONG),
        "prev" => Some(KEY_PREVIOUSSONG),
        "mute" => Some(KEY_MUTE),
        "stop" => Some(KEY_STOP),
        _ => None,
    }
}

fn write_event(fd: &std::fs::File, event_type: u16, code: u16, value: i32) {
    let ev = libc::input_event {
        time: libc::timeval {
            tv_sec: 0,
            tv_usec: 0,
        },
        type_: event_type,
        code,
        value,
    };
    let ptr = &ev as *const libc::input_event as *const libc::c_void;
    unsafe {
        libc::write(fd.as_raw_fd(), ptr, std::mem::size_of::<libc::input_event>());
    }
}

fn syn(fd: &std::fs::File) {
    write_event(fd, EV_SYN, 0, 0);
}

pub struct UinputEmitter {
    mouse: std::fs::File,
    keyboard: std::fs::File,
}

impl UinputEmitter {
    pub fn new() -> Result<Self, String> {
        let mouse = Self::create_device(
            "napper-mouse\0",
            &[EV_KEY, EV_REL],
            &[BTN_LEFT, BTN_RIGHT],
            &[REL_X, REL_Y, REL_WHEEL, REL_HWHEEL],
        )?;
        let keyboard = Self::create_device(
            "napper-keyboard\0",
            &[EV_KEY],
            &[
                KEY_A, KEY_B,
                2, 3, 4, 5, 6, 7, 8, 9, 10, 11,
                KEY_ENTER, KEY_TAB, KEY_SPACE, KEY_BACKSPACE, KEY_DELETE, KEY_ESC,
                KEY_UP, KEY_DOWN, KEY_LEFT, KEY_RIGHT,
                KEY_PAGEUP, KEY_PAGEDOWN, KEY_HOME, KEY_END, KEY_INSERT,
                KEY_LEFTCTRL, KEY_LEFTSHIFT, KEY_LEFTALT, KEY_LEFTMETA,
                KEY_VOLUMEUP, KEY_VOLUMEDOWN, KEY_PLAYPAUSE, KEY_NEXTSONG,
                KEY_PREVIOUSSONG, KEY_MUTE, KEY_STOP,
                59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 87, 88,
            ],
            &[],
        )?;
        Ok(UinputEmitter { mouse, keyboard })
    }

    fn create_device(
        name: &str,
        evbits: &[u16],
        keybits: &[u16],
        relbits: &[u16],
    ) -> Result<std::fs::File, String> {
        let file = std::fs::OpenOptions::new()
            .write(true)
            .open("/dev/uinput")
            .map_err(|e| format!("Failed to open /dev/uinput: {e}"))?;

        let fd = file.as_raw_fd();

        for &bit in evbits {
            unsafe {
                if libc::ioctl(fd, UI_SET_EVBIT, bit as libc::c_int) < 0 {
                    return Err(format!("ioctl UI_SET_EVBIT: {}", std::io::Error::last_os_error()));
                }
            }
        }

        for &bit in keybits {
            unsafe {
                if libc::ioctl(fd, UI_SET_KEYBIT, bit as libc::c_int) < 0 {
                    return Err(format!("ioctl UI_SET_KEYBIT: {}", std::io::Error::last_os_error()));
                }
            }
        }

        for &bit in relbits {
            unsafe {
                if libc::ioctl(fd, UI_SET_RELBIT, bit as libc::c_int) < 0 {
                    return Err(format!("ioctl UI_SET_RELBIT: {}", std::io::Error::last_os_error()));
                }
            }
        }

        let mut dev: libc::uinput_user_dev = unsafe { std::mem::zeroed() };
        let name_bytes = name.as_bytes();
        let copy_len = name_bytes.len().min(79);
        for (i, &b) in name_bytes[..copy_len].iter().enumerate() {
            dev.name[i] = b as libc::c_char;
        }
        dev.id.bustype = BUS_USB;
        dev.id.vendor = 0x1d6b;
        dev.id.product = 0x0001;
        dev.id.version = 1;

        let dev_ptr = &dev as *const libc::uinput_user_dev as *const libc::c_void;
        unsafe {
            libc::write(fd, dev_ptr, std::mem::size_of::<libc::uinput_user_dev>());
        }

        unsafe {
            if libc::ioctl(fd, UI_DEV_CREATE) < 0 {
                return Err(format!("ioctl UI_DEV_CREATE: {}", std::io::Error::last_os_error()));
            }
        }

        Ok(file)
    }

    fn press_key(&self, code: u16) {
        write_event(&self.keyboard, EV_KEY, code, 1);
        syn(&self.keyboard);
    }

    fn release_key(&self, code: u16) {
        write_event(&self.keyboard, EV_KEY, code, 0);
        syn(&self.keyboard);
    }

    fn emit_with_modifiers(&self, keycode: u16, modifiers: &[String]) {
        let mod_codes: Vec<_> = modifiers.iter().filter_map(|m| str_to_modifier(m)).collect();
        for &c in &mod_codes {
            write_event(&self.keyboard, EV_KEY, c, 1);
        }
        write_event(&self.keyboard, EV_KEY, keycode, 1);
        syn(&self.keyboard);
        write_event(&self.keyboard, EV_KEY, keycode, 0);
        for &c in mod_codes.iter().rev() {
            write_event(&self.keyboard, EV_KEY, c, 0);
        }
        syn(&self.keyboard);
    }
}

impl InputEmitter for UinputEmitter {
    fn handle(&mut self, event: &ClientMessage) {
        match event {
            ClientMessage::MouseMove { dx, dy } => {
                if *dx != 0 {
                    write_event(&self.mouse, EV_REL, REL_X, *dx);
                }
                if *dy != 0 {
                    write_event(&self.mouse, EV_REL, REL_Y, *dy);
                }
                syn(&self.mouse);
            }
            ClientMessage::MouseClick { button, action } => {
                let btn = match button.as_str() {
                    "right" => BTN_RIGHT,
                    "middle" => BTN_MIDDLE,
                    _ => BTN_LEFT,
                };
                match action.as_str() {
                    "down" => {
                        write_event(&self.mouse, EV_KEY, btn, 1);
                        syn(&self.mouse);
                    }
                    "up" => {
                        write_event(&self.mouse, EV_KEY, btn, 0);
                        syn(&self.mouse);
                    }
                    _ => {
                        write_event(&self.mouse, EV_KEY, btn, 1);
                        syn(&self.mouse);
                        write_event(&self.mouse, EV_KEY, btn, 0);
                        syn(&self.mouse);
                    }
                }
            }
            ClientMessage::MouseScroll { delta, horizontal } => {
                let axis = if horizontal.unwrap_or(false) {
                    REL_HWHEEL
                } else {
                    REL_WHEEL
                };
                write_event(&self.mouse, EV_REL, axis, -*delta);
                syn(&self.mouse);
            }
            ClientMessage::KeyPress { key, modifiers } => {
                if let Some(code) = str_to_keycode(key) {
                    self.emit_with_modifiers(code, modifiers);
                }
            }
            ClientMessage::KeyHold { key, modifiers } => {
                if let Some(code) = str_to_keycode(key) {
                    for m in modifiers {
                        if let Some(mc) = str_to_modifier(m) {
                            write_event(&self.keyboard, EV_KEY, mc, 1);
                        }
                    }
                    write_event(&self.keyboard, EV_KEY, code, 1);
                    syn(&self.keyboard);
                }
            }
            ClientMessage::KeyRelease { key } => {
                if let Some(code) = str_to_keycode(key) {
                    write_event(&self.keyboard, EV_KEY, code, 0);
                    syn(&self.keyboard);
                }
            }
            ClientMessage::MediaAction { action } => {
                if let Some(code) = media_action(action) {
                    self.press_key(code);
                    self.release_key(code);
                }
            }
            _ => {}
        }
    }
}

impl Drop for UinputEmitter {
    fn drop(&mut self) {
        unsafe {
            libc::ioctl(self.mouse.as_raw_fd(), UI_DEV_DESTROY);
            libc::ioctl(self.keyboard.as_raw_fd(), UI_DEV_DESTROY);
        }
    }
}
