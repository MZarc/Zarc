<div align="center">

<img src="icon.png" width="128" height="128" style="border-radius: 28px; box-shadow: 0 12px 32px rgba(0,0,0,0.7);" alt="Zarc Vault Icon" />

# ZARC
### Zero-Knowledge Hardware-Backed Encrypted Vault & Disguised Polyglot Container Engine for Android

**An uncompromising, high-security offline media vault, disguised steganographic archive system, and encrypted `.zrc` file manager.**  
*Native Rust Cryptographic Core · libsodium Streaming AEAD · Android Keystore StrongBox · Air-Gapped*

---

[![Platform](https://img.shields.io/badge/Platform-Android%2024%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#prerequisites)
[![Core](https://img.shields.io/badge/Core-Rust%201.85%2B-DEA584?style=for-the-badge&logo=rust&logoColor=white)](#native-security-core)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](#vault-capabilities-in-depth)
[![Crypto](https://img.shields.io/badge/Crypto-XChaCha20--Poly1305-6f42c1?style=for-the-badge&logo=security&logoColor=white)](#-cryptographic-architecture)
[![KDF](https://img.shields.io/badge/KDF-Argon2id-critical?style=for-the-badge)](#-project-zarc--disguised-polyglot-photo-archives)
[![Network](https://img.shields.io/badge/Network-0%25%20Offline%20(Air--Gapped)-success?style=for-the-badge)](#why-zarc-is-not-a-normal-gallery)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue?style=for-the-badge)](LICENSE)

[Why Zarc Differs](#-why-zarc-is-not-a-normal-gallery) • [Disguised Polyglot Archives](#-project-zarc--disguised-polyglot-photo-archives) • [File Explorer](#-zarc-file-explorer--dedicated-encrypted-zrc-container-manager) • [Cryptographic Architecture](#-cryptographic-architecture) • [Vault Capabilities](#-vault-capabilities-in-depth) • [Repository Structure](#-repository-structure) • [Building](#-building-and-verification)

</div>

---

## ⚡ Why Zarc is NOT a Normal Gallery

> [!IMPORTANT]
> **Zarc is fundamentally not an ordinary photo gallery or camera-roll viewer.**  
> It does not index your filesystem, it never monitors your `DCIM/` directory, and it **never** leaves unencrypted cleartext on device flash storage.

Most commercial "photo locker" and "calculator vault" applications rely on **security theater**:
- They rename `.jpg` extensions to `.bin` or drop a `.nomedia` file into a hidden directory.
- They present a PIN screen, but keep raw unencrypted photos sitting directly on flash memory.
- Connecting the phone to a PC over USB, pulling storage via ADB, or using a third-party file manager exposes every single image in cleartext.

### How Zarc Operates Differently:

| Principle | Traditional "Vaults" | ZARC Architecture |
| :--- | :--- | :--- |
| **Data at Rest** | Raw files renamed or hidden | **100% Ciphertext** using authenticated XChaCha20-Poly1305 streaming AEAD |
| **Metadata Protection** | Filenames and EXIF readable on disk | **Sealed inside an encrypted catalog (`index.bin`)**; disk contains only random UUIDs |
| **Master Key Storage** | Hardcoded passwords or shared prefs | **Hardware Security Module (TEE / StrongBox)**; non-exportable hardware isolation |
| **System Cleaners** | Vulnerable to OEM "cleanup" boosters | **Stored in `Context.noBackupFilesDir`**; immune to junk cleaners and cloud sync leaks |
| **Network Attack Surface** | Sends analytics, ads, and telemetry | **Strictly Air-Gapped**: `android.permission.INTERNET` is completely omitted |
| **Data Tampering** | Silent corruption or partial reads | **Fail-Closed**: Any bit-flip, truncation, or block reorder causes immediate auth failure |

---

## 🗃️ PROJECT ZARC — Disguised Polyglot Photo Archives

One of Zarc's flagship capabilities is **Disguised Polyglot Archives** (`<custom_name>.jpg` or `.zarc`). This engine allows you to package dozens or hundreds of encrypted private photos inside a single, genuine JPEG picture (with any custom file name you choose) that opens normally in any standard photo viewer.

```mermaid
flowchart TD
    subgraph GenuineCarrier ["1. Outer Disguise (Genuine JPEG Image)"]
        SOI["SOI Marker (0xFF, 0xD8)"] --> JPEG_SCAN["Compressed Scan Data (Visible Cover Photo)"]
        JPEG_SCAN --> EOI["EOI Marker (0xFF, 0xD9)"]
    end

    subgraph EncryptedPayload ["2. Authenticated ZARC Encrypted Binary Payload"]
        HEADER["Fixed Public Header (Magic: 'ZARC' · Version · Flags)"]
        SALT["Argon2id Salt & Key-Wrapping Nonce"]
        DEK["Wrapped Content Key (DEK)"]
        PHOTOS["Sanitized Photos 1..N (XChaCha20-Poly1305 Stream)"]
        MANIFEST["Encrypted JSON Manifest (Filenames · Dimensions · Sizes)"]
        HEADER --> SALT --> DEK --> PHOTOS --> MANIFEST
    end

    subgraph FixedTrailer ["3. 32-Byte Fixed-Length Trailer & Locator"]
        LOCATOR["Payload Offset (u64) · Payload Length (u64)<br/>Header Len (u32) · Version (u16) · Flags (u16) · Magic 'ZARC' (4B)"]
    end

    EOI -.->|"Appended Data"| HEADER
    MANIFEST -.->|"Direct Seek Target"| LOCATOR
```

### Key Technical Properties:

1. **Outer Disguise Compatibility**:
   - The file begins with standard JPEG SOI (`0xFF, 0xD8`) and ends its visible stream with JPEG EOI (`0xFF, 0xD9`).
   - Stock Android gallery apps, Google Photos, chat apps (WhatsApp, Telegram, Signal), and desktop image viewers open and display the cover photo without errors or warnings.
2. **Lossless Metadata Sanitization in Pure Rust**:
   - Before packaging, every source image (JPEG, PNG, WebP) is stripped of GPS coordinates, camera serial numbers, EXIF timestamps, IPTC, and XMP metadata at the byte level in native Rust without generational transcoding loss.
3. **Argon2id + XChaCha20-Poly1305 AEAD**:
   - Archive encryption keys are derived from your passphrase using **Argon2id** (`m_cost`: 64 MiB, `t_cost`: 3 passes, `p_cost`: 4 lanes), providing hardware resistance against GPU and ASIC cracking rigs.
   - All inner photo bytes, filenames, dimensions, and metadata remain 100% encrypted until unlocked.
4. **Deterministic $\mathcal{O}(1)$ Trailer Locator**:
   - The extraction engine seeks directly to the last 32 bytes of the file, verifies the trailer magic, and jumps directly to the encrypted payload without scanning the entire file.
5. **Interactive Decrypted Gallery & In-Place Inspection**:
   - Opening an archive immediately shows the genuine cover photo without needing a password.
   - Entering the passphrase decrypts the inner catalog into an interactive session-cached gallery featuring full-screen pinch-zoom, mini-roll carousel, and selective or bulk export via the Android Storage Access Framework (SAF).

---

## 🗂️ ZARC FILE EXPLORER — Dedicated Encrypted `.zrc` Container Manager

Zarc's second flagship subsystem is a **complete, isolated file manager for `.zrc` containers**. A `.zrc` file is one picture or video sealed into a single authenticated container that no gallery, viewer, media scanner, or cloud service can open as media. Zarc opens it with one tap, and the same file opens in any Zarc install on any device.

The File Explorer is deliberately **not a side sheet or a gallery filter**. It is a full-screen, vault-parity surface with its own top bar, a floating bottom navigation (Roll · Albums · Sort & filter), paged date grid, fast scrollbar, swipe-to-select, selection actions, albums and favourites, immersive viewer, MiniRoll, split view, video playback, and persistent rotate/flip editing.

```mermaid
flowchart TD
    subgraph Intake ["1. Intake — SAF Media Picker"]
        PICK["Images & Videos<br/>one media item per container"]
    end

    subgraph Container ["2. Portable .zrc Container (ZRC1)"]
        MAGIC["Magic 'ZRC1' (4 bytes)"]
        META_LEN["u32 BE sealed-metadata length"]
        META["Sealed Metadata (AEAD)<br/>name · mime · size · created"]
        MEDIA_LEN["u32 BE sealed-media length"]
        MEDIA["Sealed Media Bytes (AEAD)<br/>XChaCha20-Poly1305 · random 24-byte nonce"]
        MAGIC --> META_LEN --> META --> MEDIA_LEN --> MEDIA
    end

    subgraph Explorer ["3. Isolated Zarc File Explorer"]
        SCAN["On-demand folder scan<br/>entry · refresh · menu rescan"]
        GRID["Paginated date-header grid<br/>200 containers per page · 2–6 columns · fast scrollbar"]
        SELECT["Swipe-to-select + selection bar<br/>Favourite · Delete · More"]
        ALBUMS["Albums tab<br/>Recents · Favourites · user albums<br/>organised in app-private storage"]
        VIEWER["Vault-parity viewer<br/>MiniRoll · split view · rotate/flip + save prompt"]
        VIDEO["Secure video playback<br/>settled-page gating · muted by default<br/>mute/unmute · orientation-aware fullscreen"]
        SCAN --> GRID --> SELECT --> VIEWER
        GRID --> ALBUMS
        GRID --> VIEWER
        VIEWER --> VIDEO
    end

    PICK -->|"seal metadata and media"| MAGIC
    MEDIA -.->|"decrypt for viewing"| VIEWER
    MEDIA -.->|"decrypt video to private cache"| VIDEO
```

### Key Technical Properties:

1. **One Sealed Media Item per `.zrc`**:
   - File layout: `"ZRC1"` magic, 32-bit big-endian sealed-metadata length, the sealed metadata JSON (`name`, `mime`, `size`, `created`), 32-bit big-endian sealed-media length, and the sealed media payload.
   - Both metadata and media are authenticated with the platform AEAD (`XChaCha20-Poly1305-IETF`, random 24-byte nonce, `zarc.blob.v1` associated data). The media is never stored in cleartext, and the filename only reveals a chronological container name such as `zarc_ddmmyyyyhhmmss.zrc`.
   - One media item per file keeps containers simple, independently shareable, and easy to manage or delete individually.
2. **Portable by Design, Not Device-Bound**:
   - `.zrc` files use a versioned application-wide container key, so a container created on one phone opens in any Zarc install on any device — it is not tied to the vault master key or to one device's Keystore.
   - Only Zarc can read the payload; no other app on the phone can interpret the bytes as media. The exact trust boundary is documented in [`SECURITY.md`](SECURITY.md). For user-passphrase-protected archives, use the vault or the Disguised Polyglot Archive engine above.
3. **Granted-Folder Storage Access Framework Architecture**:
   - The user grants one folder through the system folder picker; Zarc persists read/write access and stores new `.zrc` files directly inside it.
   - Scanning is explicit and on demand — on entry, via the top-bar refresh button, or from the menu — with no background polling or filesystem watch loop. Writable grants are verified and stale read-only grants produce an actionable re-grant message.
   - The overflow menu exposes **Open a `.zrc` file** (pick one container from anywhere on the phone), **Choose folder** (grant or replace the watched folder), and **Scan for new files**; on the Albums tab it also exposes **New album**.
4. **Vault-Parity UI, Fully Isolated from the Gallery**:
   - Opening File Explorer composes it as its own screen and returns early from the vault shell: the gallery beneath is not composed and no vault chrome or gesture can respond behind it.
   - **Top bar**: back button, **Zarc File Explorer** title, file count and total size, one-tap refresh scan, and overflow menu; the granted folder is always visible beneath the title and opens the folder picker when tapped.
   - **Date-header grid**: containers are grouped by month with filenames and real thumbnails, including video frame thumbnails extracted with `MediaMetadataRetriever`. Pinch changes the grid smoothly between 2 and 6 columns.
   - **Large-folder pagination**: only 200 containers are materialised per page; scrolling near the bottom loads the next page and recomposes the visible rows only.
   - **Fast scrollbar**: a draggable timeline thumb with a floating date pill navigates long folders.
   - **Swipe-to-select**: long-press to arm the sweep, then drag across cells; the pressed cell decides whether the sweep adds or removes, so crossing selected cells never toggles them unexpectedly. Layout-based hit resolution covers fast swipes accurately, and resting at an edge auto-scrolls while sweeping.
   - **Selection bar**: **Favourite**, **Delete**, and **More**; More offers **Export** (decrypt selected containers next to them through SAF) and **Move to album**.
   - **Bottom navigation**: a floating **Roll · Albums · Sort & filter** bar; the Sort & filter item carries a badge while a non-default sort or filter is active.
   - **Create (FAB)**: picks images or videos from the system picker and seals each into its own `.zrc` in the granted folder.
5. **Built-in Viewer, MiniRoll, and Dual-Pane Split View**:
   - Opens any container in full-screen with immersive chrome: close button, filename, size/page/type line, and overflow actions **Details**, **Rotate 90°**, **Flip horizontal** (images), **Open in split window**, **Open with another app** (temporary decrypted copy handed over through `FileProvider`), and **Delete**.
   - **MiniRoll** shows real thumbnails of every container in the current set, enlarges and outlines the current item, and jumps to any item on tap.
   - **Split view** renders two independent pagers side by side (or stacked), with a draggable hairline divider and a MiniRoll in each pane. Every pane carries its own **choose-photo** button: the picker has **Roll** and **Albums** tabs, so the second pane can be filled from any album of the folder. The vault and private-area split viewers offer the same two tabs.
   - Plain swipes page between items; pinch zoom claims the gesture only after touch slop so a plain drag always pages. Zoom, pan, MiniRoll, split view, and video playback all mirror the vault gallery's behaviour.
6. **Persistent Rotate/Flip Editing — Save or Discard**:
   - Rotate 90° and horizontal flip are applied non-destructively to the live view. The header exposes dedicated rotate and flip icons, correct and distinct from overflow actions.
   - Leaving the viewer or pressing system Back with pending edits opens a **Save changes?** dialog with **Save** on the left and **Discard** on the right. There is no Cancel button.
   - **Save** re-encodes the transformed pixels, re-seals metadata and media, and writes the updated container back in place. **Discard** drops the transforms and closes without touching the encrypted file.
7. **Robust Video Playback and Orientation-Aware Fullscreen**:
   - Videos play directly from the sealed container in a built-in ExoPlayer surface — no external app required. Decrypted playback data lives only in a private cache file deleted when the surface leaves composition.
   - Playback is gated to the **fully settled, current page**: adjacent pre-rendered pages and half-swiped pages prepare without autoplaying. Swiping away pauses immediately; the video resumes only once its page is fully settled again, preserving the user's chosen play/pause intent.
   - Videos start **muted by default**. A mute/unmute button and a fullscreen button sit above the scrubber on the right side.
   - Fullscreen opens a secure dialog with system bars hidden and locks the activity to the video's own orientation — **portrait for portrait videos, landscape for landscape videos** — using Media3's video size and rotation metadata. Playback position and play state carry into and out of fullscreen, Back exits fullscreen first, and the previous orientation is restored on exit.
8. **Albums, Favourites, and Sort & Filter**:
   - **Albums tab**: the system albums **Recents** and **Favourites** come first, then your own albums as cards. Long-press an album to **Rename**, **Change cover image**, or **Delete** it — deleting an album never touches the containers inside. **New album** lives in the overflow menu while the Albums tab is open.
   - **Storage — out of cleaner reach**: albums live in one JSON document per granted folder inside the app's private storage (`noBackupFilesDir`), keyed by a hash of the folder's uri — the same home as the vault's sealed catalog, so junk cleaners, file managers and folder sync can never delete the organisation, and the shared folder itself holds `.zrc` containers only. Older builds kept a hidden `.zarc_albums.json` inside the folder where a cleaner could take every album with it; that document is migrated into the sandbox once, verified by reading it back, and only then deleted from the folder. The document holds album names, the container URIs they group, favourite marks and optional covers — no media bytes and no sealed metadata, which stay sealed inside each container. Parsing is defensive: a malformed or partially written document yields the albums it can still describe instead of hiding all of them. The format and the trust boundary are documented in [`FILE_FORMAT.md`](docs/FILE_FORMAT.md).
   - **The honest limit**: the album organisation travels with the app, not with the folder — clearing Zarc's app data removes it exactly like it removes the vault itself (the encrypted backup is the answer to that, as documented above), and copying `.zrc` files to another phone carries the media but not the grouping.
   - **Favourites**: favouriting containers from the selection bar files them under **Favourites**; the mark travels with the folder's album document.
   - **Sort & filter**: order the grid by **Newest, Oldest, Name, Largest** and show **All, Images, or Videos**; the choice applies to the roll and any open album and is held for the session.
   - **Lazy pickers everywhere**: the split-view pickers, the move-to-album sheet, and the album grids are height-bounded lazy lists — only the visible rows are composed — and thumbnails decode on demand through the shared LRU cache.

---

## 🔒 Cryptographic Architecture

```mermaid
flowchart TD
    subgraph Keystore ["Hardware Security Module (TEE / StrongBox)"]
        KEK["AES-256-GCM Master Key<br/>Non-Exportable · Hardware Keymaster"]
    end

    subgraph Memory ["Ephemeral Volatile Memory (Zeroized on Lock)"]
        VMK["Vault Master Key (VMK)<br/>256-bit CSPRNG · Ephemeral"]
        GATE["Auth-Bound Keystore Key<br/>AES-256-GCM · BIOMETRIC_STRONG"]
        PVK["Private Vault Subkey<br/>Independent Random 256-bit"]
        DEK["Per-Object DEK<br/>256-bit Key per Media Item"]
    end

    subgraph FlashStorage ["Encrypted Storage (noBackupFilesDir)"]
        INDEX["Encrypted Catalog (index.bin)<br/>XChaCha20-Poly1305 Sealed"]
        BLOB["Encrypted Object Blobs<br/>Streaming AEAD · 64 KB Chunks · UUIDs"]
    end

    KEK -->|"Unwraps at launch"| VMK
    GATE -->|"Wraps on biometric unlock"| PVK
    VMK -->|"Encrypts Catalog"| INDEX
    VMK -->|"Wraps DEK (Main Vault)"| DEK
    PVK -->|"Wraps DEK (Private Vault)"| DEK
    DEK -->|"Encrypts Media Stream"| BLOB
```

### Cryptographic Parameters

| Component | Specification | Description |
| :--- | :--- | :--- |
| **Symmetric Cipher** | `crypto_secretstream_xchacha20poly1305` | 192-bit nonce, 256-bit key, streaming authenticated encryption with IETF draft compliance |
| **Chunking & Streaming** | 64 KiB Chunks with Poly1305 MAC | Incremental authentication tags (`TAG_MESSAGE` / `TAG_FINAL`) prevent truncation attacks |
| **Key Wrapping** | `crypto_aead_xchacha20poly1305_ietf` | Authenticated envelope encryption with contextual Additional Authenticated Data (AAD) |
| **Key Derivation (KDF)** | **Argon2id** | 64 MiB memory cost, 3 iterations, 4 parallel lanes for maximum password defense |
| **Subkey Derivation** | BLAKE2b Subkey KDF | Legacy private areas only (`zarc.private.v1`); new private areas use an independent random subkey |
| **Memory Sanitization** | Rust `zeroize` & JVM sweeps | Keys and sensitive plaintext buffers are explicitly overwritten with zeroes upon lock |

---

## 📱 Vault Capabilities In-Depth

### 1. High-Performance Encrypted Roll
- **Engineered for 10,000+ Items**: Paginated memory windowing with LRU thumbnail caching ensures fluid 120Hz scrolling across large libraries without Out-Of-Memory crashes.
- **Precision Fast Scrollbar**: Custom timeline thumb tracker mapped 1:1 to library dates, providing buttery-smooth navigation.
- **Responsive 2–6 Column Grid**: Dynamic pinch-to-zoom grid transitions smoothly between 2 and 6 columns.
- **Batch Selection**: Header-level and item-level checkmarks paired with a quick-action bottom bar (Favorite, Delete, More). More carries the metadata and organisation actions plus **Export to device**, which decrypts the selection into a folder you pick through SAF and reports what happened — a refusal names its reason instead of failing silently.

### 2. Immersive Viewer & Dual-Pane Split View
- **Multi-Touch Gesture Zoom**: Fluid pinch-to-zoom (1×–6×) starting right from 1.0x with double-tap snap and panning.
- **Interactive Bottom Filmstrip**: Sleek horizontal thumbnail carousel (Samsung Gallery style) for seamless browsing.
- **Dual-Pane Split Screen**: Compare two photos or videos side-by-side with independent zoom, pan, and a zero-gap hairline divider. Each pane has its own **choose-photo** button whose picker offers **Roll** and **Albums** tabs, so either pane can be filled from any album of the area being viewed.
- **Rotate & Flip Editing**: Dedicated header actions offer **Rotate 90°** and **Flip horizontal** on images for the vault, private area, and File Explorer viewers. Edits stay non-destructive until saved; closing or pressing Back with pending edits prompts **Save changes?** with **Save** left and **Discard** right. **Save** re-encrypts the transformed image into the vault and refreshes the gallery; **Discard** leaves the original untouched. Crop is intentionally not part of the editing surface.
- **Technical Inspector**: Modal displaying exact uncompressed size, dimensions, capture timestamp, MIME format, and encryption metadata.

### 3. Concealed Biometric Private Vault & Stealth PIN
- **Zero-Trace Secret Entry**: Completely absent from standard navigation bars. Accessible solely via a **long-press directly on the title header text** (*"Photos"*, *"Videos"*, or *"All"*).
- **Hardware Biometric Gate**: Unlocks via Android `BiometricPrompt` with a strong-biometric `CryptoObject`; the private subkey is released only after the platform authorises the Keystore wrap/unwrap operation.
- **Dynamic Time-Based App Stealth PIN**: Optional stealth launch lock requiring a dynamic mathematical time formula:
  $$\text{PIN} = \text{Current Minute } (MM) + \text{Reversed 24h Hour } (\text{rev}(HH))$$
  *(Example: at 14:09, Minute is `09`, Hour is `14` $\rightarrow$ reversed `41`, producing PIN `0941`)*.
- **Instant Relock & Key Purge**: Minimizing or switching away from Zarc immediately zeroes the private keys in RAM, clears every in-memory media cache, deletes decrypted archive sessions and relocks the vault. `FLAG_SECURE` blocks screenshots and recent-task previews app-wide.

### 4. 30-Day Encrypted Recycle Bin
- **Retention Countdown**: Soft-deleted files track remaining retention days (`29d left`, `today`).
- **Automatic Permanent Shredding**: Media past 30 days is overwritten and purged from disk — in the normal bin *and* in the private bin, evaluated on every app start, on every return to the foreground and whenever a bin is opened, so the countdown is never a label lying about retained data.
- **Full Preview & Restore**: Preview binned photos full-screen and restore them to the active vault with a single tap (restarting the 30-day window from scratch).

### 5. Modern Midnight OLED Architecture & Design
- **True OLED Black Background**: Optimized for battery efficiency and high-contrast viewing on AMOLED screens.
- **Hairline Tactile Borders**: 1dp subtle gradient boundaries eliminate visual noise.
- **Offline Typography**: Bundled Google Fonts Andika rendered completely offline with zero web font fetching.
- **Tactile Haptic Feedback**: Subtle vibration cues for navigation, selection toggles, long presses, and gestures.

### 6. Encrypted Backup & Restore
- **Survives an Uninstall**: `noBackupFilesDir` is the most private place in the sandbox — and the sandbox dies with the app. The backup writes a copy of the whole vault *outside* it, through the system file picker, to Downloads, an SD card or any folder the user chooses.
- **Passphrase-Wrapped Keys, Never Stored**: the backup contains the vault master key wrapped by an Argon2id key derived from the backup passphrase (the same envelope format the recovery feature uses), plus a witness that proves the unwrapped key is the real master key. A wrong passphrase cannot produce a usable key, and no copy of the passphrase is kept anywhere.
- **Private Area Included**: while the Private Vault is unlocked, its subkey is wrapped with the same passphrase and travels with the backup; on restore it is re-wrapped for the new device behind one fresh biometric authentication.
- **Fail-Safe Restore**: the backup is first staged inside the sandbox and only the summary is shown ("this backup holds 42 items, created …"). Nothing is erased until the user confirms; a backup that fails to open — wrong passphrase, truncated download, foreign file — leaves the live vault byte-for-byte untouched.
- **Persistent Warning**: the Settings screen shows a red warning until a first backup exists, because uninstalling the app or clearing its data permanently deletes the vault otherwise.

### 7. Uninstall Protection — and Its Honest Limit
- **Blocking the Uninstall** is possible **only** on a device that was provisioned for Zarc as Device Owner (or Profile Owner): Android then allows the uninstall to be blocked through the device policy manager, and the Settings screen shows that switch only where it truly works.
- **"Clear app data" cannot be blocked by anyone.** No API exists — for a device owner or any other app — that stops the user, a cleaner app or a factory reset from wiping an app's data. Any app that claims otherwise would be security theater.
- The Settings screen states this plainly instead of showing a switch that cannot deliver. The encrypted backup is the mechanism that actually protects the media when the app itself goes away.

### 8. Swipe to Select
- **Long press, then sweep**: a long press starts the selection and toggles the pressed cell; the finger then drags over the grid and toggles every cell it crosses. In the roll, the albums, the private area, the bin, and Zarc File Explorer alike.
- **Accurate on a fast swipe**: the cells are resolved through the grid's layout information, so a swipe that outruns the event stream still selects the whole rectangle it covered — the swept range is the rectangle between the anchor cell and the cell under the finger, rows and columns included.
- **Edge auto-scroll**: resting against the top or bottom edge scrolls the grid and keeps sweeping, so one long drag can cross a whole month of media without lifting.
- A plain drag still scrolls the grid as before: the drag only becomes a selector after the long press.

### 9. Robust Video Playback, Audio, and Orientation-Aware Fullscreen
- **Built-in Encrypted Video Pipeline**: Videos in the vault, private area, and `.zrc` containers play inside the app using Media3 ExoPlayer. The engine decrypts the video into a private cache file, plays it, and deletes the file when the surface leaves composition. Gallery and File Explorer video thumbnails are extracted from decrypted frames when no pre-generated thumbnail exists.
- **Settled-Page Playback Guard**: A video plays only when its pager page is the current page, fully settled, not scrolling, and not hidden behind the fullscreen dialog. Adjacent pre-rendered pages and half-swiped pages prepare silently and never autoplay. Swiping away pauses immediately; returning to the settled page resumes only if the user's play intent is still active.
- **Muted by Default**: videos start with volume at zero. A **mute/unmute** button sits above the scrubber on the right, along with the **fullscreen** button. The mute state carries into fullscreen and back.
- **Portrait and Landscape Fullscreen**: fullscreen opens in a secure dialog with system bars hidden, locks the activity to the video's own orientation — portrait for portrait videos, landscape for landscape videos — based on Media3's reported video size and rotation metadata (falling back to stored media dimensions), and restores the prior orientation on exit. Playback position and play state are handed back seamlessly, Back exits fullscreen before leaving the viewer, and `configChanges` keeps the activity alive across the orientation switch.
- **Consistent in Split View**: the same guarded video surface is used by the main viewer pager and every split-view pane, so each pane independently follows its own settled page.

### 10. Zarc in the Share Sheet, and `.zrc` Containers
- **Share into Zarc from any app**: Zarc appears in the system share sheet for images and videos. Anything shared into it is encrypted straight into the vault and the *gallery* — no picker, no confirmation, and the app never opens. If the gallery is already on screen, it appears there immediately.
- **Portable `.zrc` containers**: turn a picture or video into one sealed `.zrc` file that no gallery, viewer, or scanner on the phone can open — the bytes are authenticated AEAD data, not media. Each `.zrc` holds one media item, opens with one tap in Zarc, and moves between Zarc installs without device binding.
- **Dedicated manager**: browse, create, album, favourite, export, inspect, view, edit, split-view, and delete `.zrc` containers in the isolated **Zarc File Explorer** — see the [dedicated File Explorer chapter](#-zarc-file-explorer--dedicated-encrypted-zrc-container-manager) above for its full architecture and workflow.

---

## 🔍 Supported Media Formats

| Category | Supported Formats | Deliberately Excluded Formats |
| :--- | :--- | :--- |
| **Main Vault Photos** | **JPEG** (`.jpg`, `.jpeg`), **PNG** (`.png`), **WebP** (`.webp`), **HEIC** (`.heic`), **GIF** (`.gif`), **BMP** | Camera RAW (`.dng`, `.cr2`, `.nef`), TIFF, SVG vectors, PSD |
| **Main Vault Videos** | **MP4** (`.mp4`), **MKV** (`.mkv`), **MOV** (`.mov`), **WebM** (`.webm`), **3GP** (`.3gp`) | AVI, WMV, FLV, TS, ProRes (formats without hardware decoders) |
| **File Explorer `.zrc` Media** | One image or video per container, using the supported vault media formats; up to ~1.8 GB per container | Unsupported media codecs and oversized single-message payloads |
| **Disguised Archive Cover** | **JPEG only** (`0xFFD8` ... `0xFFD9`) | PNG, WebP, GIF (cannot function as polyglot outer carrier) |
| **Disguised Archive Content** | **JPEG**, **PNG**, **WebP** | Formats without byte-level metadata parsers are rejected to prevent metadata leaks |

---

## 🏛️ Repository Structure

| Directory / Module | Role & Technologies |
| :--- | :--- |
| [`android/`](file:///android/) | Android Studio Gradle project (Kotlin, Jetpack Compose, Material3, Coroutines, Media3) |
| [`android/app/src/main/java/com/zarc/vault/archive/`](file:///android/app/src/main/java/com/zarc/vault/archive/) | Disguised archive builder, parser, session decryption cache, and SAF exporter |
| [`android/app/src/main/java/com/zarc/vault/core/`](file:///android/app/src/main/java/com/zarc/vault/core/) | JNI native bridge, bindings to the Rust core, encrypted backup, and `ZrcRepository` for the `.zrc` format |
| [`android/app/src/main/java/com/zarc/vault/gallery/`](file:///android/app/src/main/java/com/zarc/vault/gallery/) | Paginated gallery engine, catalog serialization, media thumbnails, rotate/flip save path, and private vault gate |
| [`android/app/src/main/java/com/zarc/vault/keystore/`](file:///android/app/src/main/java/com/zarc/vault/keystore/) | Hardware-backed Android Keystore StrongBox / TEE key management |
| [`android/app/src/main/java/com/zarc/vault/ui/`](file:///android/app/src/main/java/com/zarc/vault/ui/) | Jetpack Compose screens, `ZrcExplorerScreen`, `ViewerAndSettings`, shared `VideoPlayerSurface`, MediaThumbnail, theme, and haptics |
| [`crates/zarc-core/`](file:///crates/zarc-core/) | Pure Rust cryptographic core (container parser, streaming AEAD, metadata sanitizer, blob seals) |
| [`crates/zarc-jni/`](file:///crates/zarc-jni/) | C-ABI JNI layer exposing Rust cryptographic primitives to Kotlin |
| [`fuzz/`](file:///fuzz/) | Continuous fuzzing harnesses (libFuzzer / `cargo-fuzz`) for container parsing and crypto bounds |
| [`third_party/libsodium/`](file:///third_party/libsodium/) | Vendored libsodium 1.0.22 with SHA-256 verification |
| [`tools/`](file:///tools/) | Cross-compilation automation scripts (`build-android.ps1`, `cargo-fuzz`) |
| [`docs/`](file:///docs/) | Binary format specifications (`FORMAT_SPEC.md`, `FILE_FORMAT.md`) and technical security documentation |

---

## 🛡️ Continuous Fuzzing & Security Auditing

The native parsing engine includes dedicated fuzz testing targets powered by `cargo-fuzz` and `libFuzzer`:

```bash
# Fuzz the 152-byte container header and trailer locator
cargo fuzz run parse_container

# Fuzz the streaming AEAD chunk decryptor and boundary handling
cargo fuzz run decrypt_stream

# Fuzz key wrapping bounds and authenticated AAD verification
cargo fuzz run wrap_key
```

---

## 🛠️ Building and Verification

### Prerequisites
- **Android SDK**: API 36 Platform (minimum SDK 24)
- **Android NDK**: Version 27.1+ (`android-ndk-r27c` recommended)
- **Rust**: 1.85+ stable with target toolchains:
  ```powershell
  rustup target add aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android
  ```
- **JDK**: OpenJDK 21
- **Gradle**: 9.6.1 (wrapper included)

### Build Commands

```powershell
# 1. Compile native Rust cryptographic libraries for all 4 Android ABIs
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build-android.ps1

# 2. Compile and package the release APK
cd android
.\gradlew assembleRelease

# 3. The signed, minified release APK will be generated at:
# android/app/build/outputs/apk/release/app-release.apk
```

### Tests

```powershell
cd android
.\gradlew testDebugUnitTest
```

---

## 📄 License

This project is licensed under the **Apache License 2.0** — see the [LICENSE](LICENSE) file for details.  
Vendored **libsodium** is distributed under the ISC License.
