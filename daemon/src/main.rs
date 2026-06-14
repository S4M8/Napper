mod input_emitter;
mod protocol;

use clap::Parser;
use input_emitter::{InputEmitter, StubEmitter, UinputEmitter};
use protocol::ClientMessage;
use tokio::io::{AsyncBufReadExt, AsyncWriteExt, BufReader};
use tokio::net::TcpListener;

#[derive(Parser)]
#[command(name = "napperd", version, about = "Napper host daemon")]
struct Cli {
    #[arg(short, long, default_value = "5420")]
    port: u16,

    #[arg(short, long, default_value = "0.0.0.0")]
    bind: String,

    #[arg(short, long)]
    verbose: bool,
}

#[tokio::main]
async fn main() {
    let cli = Cli::parse();
    let addr = format!("{}:{}", cli.bind, cli.port);
    let listener = TcpListener::bind(&addr).await.expect("Failed to bind");

    let hostname = hostname();
    println!("napperd v{} listening on {addr}", env!("CARGO_PKG_VERSION"));
    println!("hostname: {hostname}");

    loop {
        match listener.accept().await {
            Ok((stream, peer)) => {
                println!("connection from {peer}");
                tokio::spawn(handle_client(stream, hostname.clone(), cli.verbose));
            }
            Err(e) => {
                eprintln!("accept error: {e}");
            }
        }
    }
}

async fn handle_client(
    stream: tokio::net::TcpStream,
    hostname: String,
    verbose: bool,
) {
    let (reader, mut writer) = stream.into_split();
    let mut reader = BufReader::new(reader);
    let mut line = String::new();
    let mut emitter: Box<dyn InputEmitter> = match UinputEmitter::new() {
        Ok(e) => {
            println!("  using uinput emitter");
            Box::new(e)
        }
        Err(e) => {
            println!("  uinput unavailable ({e}), using stub emitter");
            Box::new(StubEmitter)
        }
    };

    loop {
        line.clear();
        match reader.read_line(&mut line).await {
            Ok(0) => {
                println!("client disconnected");
                return;
            }
            Ok(_) => {
                let trimmed = line.trim();
                if trimmed.is_empty() {
                    continue;
                }

                match serde_json::from_str::<ClientMessage>(trimmed) {
                    Ok(ClientMessage::Hello { version }) => {
                        println!("hello from client (protocol v{version})");
                        let welcome = protocol::WelcomeMessage::new(&hostname);
                        let json = serde_json::to_string(&welcome).unwrap();
                        let _ = writer.write_all(json.as_bytes()).await;
                        let _ = writer.write_all(b"\n").await;
                    }
                    Ok(ClientMessage::Ping) => {
                        if verbose {
                            println!("ping");
                        }
                        let pong = protocol::PongMessage::new();
                        let json = serde_json::to_string(&pong).unwrap();
                        let _ = writer.write_all(json.as_bytes()).await;
                        let _ = writer.write_all(b"\n").await;
                    }
                    Ok(event) => {
                        if verbose {
                            println!("recv: {trimmed}");
                        }
                        emitter.as_mut().handle(&event);
                    }
                    Err(e) => {
                        eprintln!("parse error: {e} (line: {trimmed})");
                    }
                }
            }
            Err(e) => {
                eprintln!("read error: {e}");
                return;
            }
        }
    }
}

fn hostname() -> String {
    std::fs::read_to_string("/proc/sys/kernel/hostname")
        .map(|s| s.trim().to_string())
        .unwrap_or_else(|_| "unknown".to_string())
}
