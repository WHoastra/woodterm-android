# Wood Term — Android

Native Android port of **Wood Term**, the serial + network terminal for
offshore survey device testing. Plug a USB-to-serial adapter into your phone
(USB-C / OTG) and test devices from anywhere.

Built with Kotlin + Jetpack Compose. Same deep-navy color scheme and the same
feature set as the desktop app, laid out for phones of any size.

## Features

- **Sessions as tabs** — each tab is an independent terminal with its own
  connection, display, logging, forwarding, and simulator. `+` adds a tab,
  `✕` closes one.
- **Transports**
  - **Serial (USB OTG)** — FTDI, CP210x, CH340/CH341, PL2303, CDC-ACM via
    [usb-serial-for-android](https://github.com/mik3y/usb-serial-for-android).
    Baud (standard or custom), data bits 5–8, parity N/E/O/M/S, stop bits
    1/1.5/2, flow control None / XON-XOFF / RTS-CTS / DSR-DTR.
  - **TCP Client** — host/port, optional auto-reconnect with backoff.
  - **TCP Server** — bind/port, one client at a time, returns to listening.
  - **UDP** — unicast / multicast (with interface select + MulticastLock) /
    broadcast; received datagrams tagged with source `[ip:port]`.
- **Data view** — ASCII / HEX / Mixed (hexdump) modes, Line/Raw with CR-LF-CRLF
  delimiter, cyan timestamps, dim control characters, NMEA-0183 checksum ✓/✗
  flags, auto-scroll, pause/resume buffering, clear, copy / copy-as-hex,
  adjustable font size (A− / A+).
- **Send bar** — ASCII or HEX payloads, line ending None/CR/LF/CRLF, repeat
  send at an interval, send history.
- **Logging** — raw `.raw` + timestamped `.log` streams with size-based
  rotation, auto or custom file names, share-latest via the Android share
  sheet. Files live in `Android/data/com.whoastra.woodterm/files/logs`.
- **Forward RX → UDP** — repeat anything received out over UDP
  (unicast/broadcast/multicast), per-line or raw chunks.
- **Simulator** — replay a protocol file (one sentence per line) through the
  connected transport, with interval, loop, line ending, and timestamp
  stripping; protocol library stored on the phone.
- **Configs** — save/load named session configs and whole workspaces; the JSON
  schema matches desktop Wood Term.
- **Built-in How To / User Guide** under the ⋮ menu.

## Building

Requirements: JDK 17+ and the Android SDK (platform 36). Then:

```
gradlew assembleDebug      # debug APK
gradlew assembleRelease    # release APK, signed with signing/woodterm-release.keystore
```

APKs land in `app/build/outputs/apk/<variant>/`. A ready-to-install copy is
kept in `dist/`.

> Release builds are signed with a local keystore at
> `signing/woodterm-release.keystore`, which is **not** checked into git —
> keep your own backup. Without it `assembleRelease` builds unsigned (debug
> builds always work). Installing an upgrade over a previous install requires
> the same key.

## Installing on a phone

1. Copy `dist/WoodTerm-<version>.apk` to the phone (cable, drive, chat, …).
2. Open it and allow "install from unknown sources" if prompted.
3. Plug in a USB serial adapter with an OTG adapter, open Wood Term,
   pick the port, Connect, and allow USB access.
