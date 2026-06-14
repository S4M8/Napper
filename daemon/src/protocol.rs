use serde::{Deserialize, Serialize};

#[derive(Debug, Serialize, Deserialize)]
#[serde(tag = "type")]
pub enum ClientMessage {
    #[serde(rename = "hello")]
    Hello { version: u32 },

    #[serde(rename = "mouse_move")]
    MouseMove { dx: i32, dy: i32 },

    #[serde(rename = "mouse_click")]
    MouseClick { button: String, action: String },

    #[serde(rename = "mouse_scroll")]
    MouseScroll { delta: i32, horizontal: Option<bool> },

    #[serde(rename = "key_press")]
    KeyPress {
        key: String,
        #[serde(default)]
        modifiers: Vec<String>,
    },

    #[serde(rename = "key_hold")]
    KeyHold {
        key: String,
        #[serde(default)]
        modifiers: Vec<String>,
    },

    #[serde(rename = "key_release")]
    KeyRelease { key: String },

    #[serde(rename = "media")]
    MediaAction { action: String },

    #[serde(rename = "command")]
    Command { name: String, args: Vec<String> },

    #[serde(rename = "ping")]
    Ping,
}

#[derive(Debug, Serialize)]
pub struct WelcomeMessage {
    #[serde(rename = "type")]
    pub msg_type: &'static str,
    pub hostname: String,
}

#[derive(Debug, Serialize)]
pub struct PongMessage {
    #[serde(rename = "type")]
    pub msg_type: &'static str,
}

impl WelcomeMessage {
    pub fn new(hostname: &str) -> Self {
        Self {
            msg_type: "welcome",
            hostname: hostname.to_string(),
        }
    }
}

impl PongMessage {
    pub fn new() -> Self {
        Self { msg_type: "pong" }
    }
}
