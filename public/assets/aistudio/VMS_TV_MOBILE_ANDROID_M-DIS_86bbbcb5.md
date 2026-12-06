# VMS TV — Android TV Master Design & Implementation Specification (M-DIS)

> **Purpose:** Complete, production-ready Master Design & Implementation Specification (M-DIS) for importing into **Google Android Studio** (human engineering team or Gemini in Android Studio / AI coding agent) to generate a native **Android TV APK** with **100% visual, functional, and live-streaming parity** with the verified [vms-tv.html](file:///home/parham7/.gemini/antigravity/scratch/vms-tv/vms-tv.html) prototype and the live **Zagros (`zagros.prod.didenegar.local`)** media server.

---

## 1. Document Control & Target Platform Matrix

| Parameter | Value |
|---|---|
| **App Name** | `VMS APP` (Dide Negar Android TV VMS) |
| **Package / Application ID** | `local.didenegar.vmstv` |
| **Target Form Factor** | Android TV / Google TV (`16:9` Landscape, 10-foot D-pad UX, `960×540dp` `xhdpi` & `1920×1080` `1080p` / `4K`) |
| **Android API Compatibility** | **`minSdk = 28` (Android 9 Pie)** · **`targetSdk = 34` (Android 14)** · **`compileSdk = 34`** |
| **Primary UI Stack** | **Kotlin 2.0** + **Jetpack Compose for TV** (`androidx.tv:tv-material:1.0.0`) + **Material 3** (`androidx.compose.material3`) |
| **Primary Media Stack** | **AndroidX Media3 `1.4.1`** (`media3-exoplayer`, `media3-exoplayer-rtsp`, `media3-exoplayer-hls`, `media3-datasource-okhttp`, `media3-ui`) |
| **Networking & Imaging** | **OkHttp `4.12.0`** (with Corporate Private CA trust) + **Coil `2.7.0`** |
| **Architecture** | Single-Activity MVVM / Unidirectional StateFlow (`MainActivity` + Hilt DI + Coroutines) |
| **Live Media Server** | `https://zagros.prod.didenegar.local` (go2rtc proxy · HTTPS `:443` · RTSP `:8554`) |
| **Live Server Audit Timestamp** | Verified live against `zagros.prod.didenegar.local` on **2026-12-06** |

---

## 2. Live Server Audit & Android TV Streaming Architecture (`zagros.prod.didenegar.local`)

Every protocol, codec, port, and TLS detail below was **empirically probed and verified live** against `zagros.prod.didenegar.local` for **Android 9–14 (`API 28–34`) APK compatibility**.

### 2.1 Server Discovery & Security Boundary

- **Proxy Host:** `zagros.prod.didenegar.local` (go2rtc media gateway)
- **Active Ports Verified Open:**
  - `TCP 443` — HTTPS / HTTP/2 REST API, fMP4 HLS, Progressive fMP4, JPEG Snapshots, WSS WebRTC/MSE (`Access-Control-Allow-Origin: *`)
  - `TCP 8554` — Native **RTSP** media server (`rtsp://zagros.prod.didenegar.local:8554/<uuid>`, `RTSP/1.0 200 OK` verified on all live cameras)
  - `UDP/TCP 3478` — STUN / TURN ICE relay (`192.168.1.46:3478` & `prod.didenegar.local:3478`, only needed if WebRTC is enabled)
- **MANDATORY SECURITY RULE:** The APK **MUST NEVER** connect directly to upstream camera IPs (`192.168.2.x:554`) or embed any raw camera credentials. Every live video request **MUST** route exclusively through `zagros.prod.didenegar.local` using stream UUIDs.

### 2.2 CRITICAL Android 9–14 TLS / Private CA Configuration

Live TLS inspection of `zagros.prod.didenegar.local:443` revealed an **internal corporate Private CA**:

| TLS Field | Live Observed Value |
|---|---|
| **Leaf Subject** | `CN = prod.didenegar.local` |
| **Subject Alternative Names (SAN)** | `DNS:prod.didenegar.local`, `DNS:*.prod.didenegar.local`, `DNS:*.*.prod.didenegar.local`, `DNS:*.*.*.prod.didenegar.local` |
| **Issuer (Corporate Private CA)** | `C = IR, ST = Tehran, L = Tehran, O = DideNegar, OU = Devops Team, CN = Didenegar Certificate Authority` |
| **Validity** | `2026-09-23 13:40:31 GMT` → `2027-09-23 13:55:31 GMT` |
| **Leaf SHA-256 Fingerprint** | `A9:84:2C:F1:AC:92:52:98:53:63:6C:CA:DE:55:24:0A:A7:3C:9B:98:7B:0C:D6:30:BB:32:48:D4:E9:3A:F4:AF` |

> **Why this matters on Android 9–14 (`API 28–34`):** Starting in Android 7 (API 24) and enforced strictly through Android 14 (API 34), apps ignore user-installed CAs and reject private corporate CAs with `SSLHandshakeException` unless explicitly configured in `network_security_config.xml`.

**Required Steps for the APK:**
1. Obtain the `Didenegar Certificate Authority` root CA certificate PEM from Dide Negar DevOps and place it at **`app/src/main/res/raw/didenegar_ca.pem`**.
2. Add **`app/src/main/res/xml/network_security_config.xml`** trusting both the bundled corporate CA and device-installed user CAs for `didenegar.local` domains:

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="false">
        <trust-anchors>
            <certificates src="system" />
        </trust-anchors>
    </base-config>

    <domain-config cleartextTrafficPermitted="false">
        <domain includeSubdomains="true">prod.didenegar.local</domain>
        <domain includeSubdomains="true">didenegar.local</domain>
        <trust-anchors>
            <certificates src="@raw/didenegar_ca" />
            <certificates src="user" />
            <certificates src="system" />
        </trust-anchors>
    </domain-config>
</network-security-config>
```

3. Reference `android:networkSecurityConfig="@xml/network_security_config"` on `<application>` in `AndroidManifest.xml`.
4. Note: **RTSP over TCP on port `8554`** operates on raw TCP sockets (not HTTP cleartext), so `cleartextTrafficPermitted="false"` keeps HTTPS strict while RTSP streams connect natively with zero TLS handshake overhead!

### 2.3 Empirically Verified Stream Protocol & Codec Compatibility (Android APK)

Our live probe uncovered **three critical Android playback pitfalls** on `zagros.prod.didenegar.local` and their exact server-verified solutions:

1. **Audio Track Incompatibility (`L16/8000` PCM & `PCMA/16000`) — SOLVED via `?video=h264`:**
   - `Main Workspace (Main)` (`c45e0f06-...`) sends `a=rtpmap:97 L16/8000` (raw uncompressed PCM), and `Dev-Hall 2 (Sub)` (`45d7c03a-...`) sends `PCMA/16000`. Android `Media3 RtspMediaSource` fails or stalls on unsupported RTSP audio formats.
   - **Verified Fix:** Query go2rtc RTSP with **`?video=h264`** (`rtsp://zagros.prod.didenegar.local:8554/<uuid>?video=h264`). Live `DESCRIBE` confirmed go2rtc strips incompatible audio/ONVIF metadata tracks and returns a pure hardware-decodable **`H264/90000`** (`packetization-mode=1`) SDP on **100% of streams**!
   - When the user explicitly unmutes an AAC-capable camera (`Dev-Hall 2 Main`, `MPEG4-GENERIC/8000`) in Solo Fullscreen, request `?video=h264&audio=aac`.
2. **Bare MPEG-TS HLS Times Out — SOLVED via `&mp4=h264` (fMP4 LL-HLS):**
   - Bare `https://zagros.prod.didenegar.local/api/stream.m3u8?src=<uuid>` **timed out on 5 of 6 live cameras**.
   - **Verified Fix:** Appending **`&mp4=h264`** (`https://zagros.prod.didenegar.local/api/stream.m3u8?src=<uuid>&mp4=h264`) returned **`HTTP 200 OK` on ALL 6 cameras**, serving standard fMP4 HLS (`avc1.4D0028`, `avc1.4D0029,mp4a.40.2`, `avc1.4D4029,fLaC`) — 100% natively decodable by **AndroidX Media3 `HlsMediaSource`** on Android 9–14!
3. **Android TV Hardware `MediaCodec` Multi-Decoder Budget — SOLVED via Sub-Grid / Main-Solo Policy:**
   - Android TV hardware decoders (Amlogic S905X4, MediaTek MT96xx, Realtek RTD1319) have finite concurrent `MediaCodec` surface/macroblock limits. Decoding `1× 4K (3840×2160) + 1× 2K (2688×1520) + 4× 1080p` simultaneously can cause `MediaCodec.CodecException` (`NO_MEMORY` / `INSUFFICIENT_RESOURCE`) on mid-range TV boxes.
   - **Mandatory Android TV Decoder Strategy:**
     - **2×3 Grid Mode (6 simultaneous tiles):** Default to **Sub-Stream UUID** (`704×576` / `640×480` / `1280×720`) when `subStreamId != null` (falling back to `mainStreamId` for `Building Stairwell` which has no sub-stream). Expose the `Live Stream Quality: Sub / Main` toggle in Layout Options for high-end Shield TV / flagship devices.
     - **Solo Fullscreen Mode (1 active tile):** Automatically pause/release the other 5 grid players and upgrade the focused tile to its **Main Stream UUID (`1080p / 2K / 4K`)** for razor-sharp full-screen detail!
     - **Rendering Surface:** Use **`TextureView`** (inside `AndroidView` / Compose `PlayerSurface`) for grid tiles so rounded `16dp` corners, focus scale transforms, and z-order overlays clip cleanly on Android 9–14; optionally use `SurfaceView` in Solo Fullscreen for zero-copy 4K efficiency.

### 2.4 Ordered Protocol Fallback Waterfall (`ZagrosStreamPlayer`)

Each active live tile runs an independent, lifecycle-aware `ExoPlayer` instance using this exact protocol waterfall:

| Tier | Protocol | Exact Android URL Template | Latency | Media3 Source Class | Status Badge |
|---|---|---|---|---|---|
| **1 (Primary)** | **RTSP over TCP** | `rtsp://zagros.prod.didenegar.local:8554/{uuid}?video=h264` | ~250–450 ms | `RtspMediaSource.Factory().setForceUseRtpTcp(true)` | `LIVE · RTSP` (Emerald) |
| **2 (Fallback 1)** | **fMP4 HLS (HTTPS)** | `https://zagros.prod.didenegar.local/api/stream.m3u8?src={uuid}&mp4=h264` | ~1.5–2.5 s | `HlsMediaSource.Factory(okHttpDataSourceFactory)` | `LIVE · HLS` (Sky Blue) |
| **3 (Fallback 2)** | **HTTP fMP4 (HTTPS)** | `https://zagros.prod.didenegar.local/api/stream.mp4?src={uuid}` | ~0.8–1.5 s | `ProgressiveMediaSource.Factory(okHttpDataSourceFactory)` | `LIVE · MP4` (Sky Blue) |
| **4 (Poster / Fallback)** | **JPEG Frame** | `https://zagros.prod.didenegar.local/api/frame.jpeg?src={uuid}` | Snapshot | Coil `AsyncImage` (with corporate CA `OkHttpClient`) | `OFFLINE` (Crimson) |

**Player Tuning for Low-Latency Live Surveillance (`DefaultLoadControl`):**
- `setBufferDurationsMs(minBufferMs = 400, maxBufferMs = 1500, bufferForPlaybackMs = 200, bufferForPlaybackAfterRebufferMs = 400)`
- `setPrioritizeTimeOverSizeThresholds(true)`
- `volume = 0f` by default in grid mode (unmuted only on user action in Solo Fullscreen)
- `RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(6000L)` (prevents UDP multicast/firewall packet loss on corporate LANs!)
- Automatic failover: If Tier 1 errors or stalls `> 6s` without a rendered frame → switch to Tier 2 (`HLS`) → if Tier 2 errors → Tier 3 (`fMP4`) → if all fail → mark tile `OFFLINE` and retry with exponential backoff (`3s → 6s → 12s → max 20s`).
- Real-time telemetry per tile: Read `player.videoSize` (`width×height` → `4K` / `2K` / `1080p` / `720p` / `SD`) and `DefaultBandwidthMeter` / `AnalyticsListener.onBandwidthEstimate` (`Mbps` formatted to `1` decimal place).

---

## 3. Complete Verified Camera & Stream UUID Registry (All 12 Zagros Cameras · 25 Streams)

### 3.1 Primary Live Layout: `"Dide Negar Main"` (Pinned Default · `2×3` Grid · 6 Live Cameras)

| Slot | Camera ID | Camera Label | Camera IP | Main Stream UUID (`MAIN`) | Sub Stream UUID (`SUB`) | Verified H.264 Profile & Specs (2026-12-06) |
|---|---|---|---|---|---|---|
| **1** | `dn-94` | **Open Space North** | `192.168.2.94` | `066b2652-b4a7-11ef-bf0b-50ebf6ba5f1d` | `098a02ce-c2ab-11ef-b3ba-50ebf6ba5f1d` | Main: `1920×1080` · 25 fps · H.264 (`4D0028`) · Video only<br>Sub: `704×576` · H.264 (`64001E`) |
| **2** | `dn-95` | **Dev-Hall 2** | `192.168.2.95` | `24f2ba38-b49b-11ef-a3e2-50ebf6ba5f1d` | `45d7c03a-e2f5-11ef-88af-50ebf6ba5f1d` | Main: `1920×1080` · 25 fps · H.264 (`4D002A`) + AAC (`8 kHz`)<br>Sub: `704×576` · H.264 (`4D001E`) + PCMA (`16 kHz` — strip via `?video=h264`) |
| **3** | `dn-98` | **Main Workspace** | `192.168.2.98` | `c45e0f06-b481-11ef-9c10-50ebf6ba5f1d` | `40cc75c4-b49a-11ef-b6e7-50ebf6ba5f1d` | Main: `2688×1520 (2K)` · 20 fps · H.264 (`4D4032`) + `L16/8000` (strip via `?video=h264`)<br>Sub: `704×576` · H.264 (`4D401F`) + PCMA |
| **4** | `dn-96` | **Modiriat Corridor** | `192.168.2.96` | `d55982be-b499-11ef-a3a3-50ebf6ba5f1d` | `549ecb18-b604-11ef-8f83-50ebf6ba5f1d` | Main: `1920×1080` · 25 fps · H.264 (`4D4028`)<br>Sub: `640×480` · H.264 (`4D401E`) |
| **5** | `dn-88` | **Building Stairwell** | `192.168.2.88` | `0e75e4b0-58e1-11f1-abf4-02420a000376` | `null` *(none)* | Main: `1920×1080` · 30 fps · H.264 (`4D4028`) |
| **6** | `dn-60` | **Exterior · Camera 01** | `192.168.2.60` | `087816c6-9597-11f1-9231-02420a000210` | `5270bd20-98a1-11f1-8c5a-02420a000216` | Main: `3840×2160 (4K)` · 25 fps · H.264 (`420029`)<br>Sub: `1280×720 (720p)` · H.264 (`420029`) |

### 3.2 Additional Registered Zagros Cameras (Directory · Auto-Connect / Retry)

| Camera ID | Camera Label | Camera IP | Main Stream UUID | Sub Stream UUID | Mobile Stream UUID | Live Status (2026-12-06) |
|---|---|---|---|---|---|---|
| `dn-93` | **Zagros Cam 93** | `192.168.2.93` | `004144f6-d2c2-11f1-956e-02420a00020b` | `00416be8-d2c2-11f1-956e-02420a00020b` | `null` | **Online today** (`RTSP 200 OK`, H.264 + PCMA — use `?video=h264`) |
| `dn-97` | **Zagros Cam 97** | `192.168.2.97` | `2d698394-b483-11ef-9d21-50ebf6ba5f1d` | `4d0ec4b2-e2d6-11ef-b009-50ebf6ba5f1d` | `4d0edd44-e2d6-11ef-b009-50ebf6ba5f1d` | **Online today** (`RTSP 200 OK`, H.264 + PCMA — use `?video=h264`) |
| `dn-71` | **Zagros Cam 71** | `192.168.2.71` | `04b75020-931b-11f1-976b-02420a000208` | `04b76268-931b-11f1-976b-02420a000208` | `04b7701e-931b-11f1-976b-02420a000208` | Offline (`OFF` · auto-retry) |
| `dn-87` | **Zagros Cam 87** | `192.168.2.87` | `b85da30c-5f42-11f1-9ac4-02420a000304` | `b85db4be-5f42-11f1-9ac4-02420a000304` | `null` | Offline (`OFF` · auto-retry) |
| `dn-84` | **Zagros Cam 84** | `192.168.2.84` | `f900aa50-5f40-11f1-85e2-02420a000304` | `f90121c4-5f40-11f1-85e2-02420a000304` | `null` | Offline (`OFF` · auto-retry) |
| `dn-82` | **Zagros Cam 82** | `192.168.2.82` | `f9011260-5f40-11f1-962e-02420a000304` | `f9012138-5f40-11f1-962e-02420a000304` | `null` | Offline (`OFF` · auto-retry) |

> **Runtime Online Status Sync:** On entering Live View, optionally poll `GET https://zagros.prod.didenegar.local/api/streams` to dynamically light up `online = producers.any { it.medias.isNotEmpty() }` so cameras like `dn-93` and `dn-97` automatically show `ONLINE` when their upstream feeds recover!

### 3.3 Exact Kotlin Camera & URL Builder Specification

```kotlin
package local.didenegar.vmstv.data

enum class StreamQuality { SUB, MAIN }

data class LiveCameraSpec(
    val id: String,
    val name: String,
    val zone: String,
    val directory: String,
    val ip: String,
    val mainStreamId: String,
    val subStreamId: String? = null,
    val mobileStreamId: String? = null,
    val defaultOnline: Boolean,
    val hasAacAudio: Boolean = false,
    val resolution: String,
    val fps: Int,
    val baseMbps: Float
) {
    fun resolveUuid(quality: StreamQuality, isSoloFullscreen: Boolean): String =
        if (isSoloFullscreen || quality == StreamQuality.MAIN || subStreamId == null) {
            mainStreamId
        } else {
            subStreamId
        }

    fun rtspUrl(quality: StreamQuality, isSoloFullscreen: Boolean, withAudio: Boolean = false): String {
        val uuid = resolveUuid(quality, isSoloFullscreen)
        val query = if (withAudio && isSoloFullscreen && hasAacAudio) "video=h264&audio=aac" else "video=h264"
        return "rtsp://zagros.prod.didenegar.local:8554/$uuid?$query"
    }

    fun hlsUrl(quality: StreamQuality, isSoloFullscreen: Boolean): String {
        val uuid = resolveUuid(quality, isSoloFullscreen)
        return "https://zagros.prod.didenegar.local/api/stream.m3u8?src=$uuid&mp4=h264"
    }

    fun mp4Url(quality: StreamQuality, isSoloFullscreen: Boolean): String {
        val uuid = resolveUuid(quality, isSoloFullscreen)
        return "https://zagros.prod.didenegar.local/api/stream.mp4?src=$uuid"
    }

    fun snapshotUrl(): String =
        "https://zagros.prod.didenegar.local/api/frame.jpeg?src=$mainStreamId"
}
```

---

## 4. Exact Design System & Material 3 Android TV Tokens

All screens **MUST** reproduce the exact dark obsidian Material 3 color palette, typography hierarchy, surface radii, and 10-foot TV focus choreography defined in `vms-tv.html`.

### 4.1 Color Palette (`VmsTheme.kt`)

| Token Name | Hex | Role |
|---|---|---|
| `SurfaceDim` | `#0B0B0E` | Root window background |
| `SurfaceLowest` | `#09090C` | Main video stage & AI Reports stage container |
| `SurfaceLow` | `#17171C` | `TvNavRail`, side panels, login card, modal cards, headers |
| `SurfaceContainer` | `#1E1E24` | Input fields, secondary tiles, table elevated cards |
| `SurfaceHigh` | `#282830` | Focused/hovered buttons, stepper arrow buttons |
| `SurfaceHighest` | `#33333D` | Floating speed menu, tooltips, snackbars/toasts |
| `TableCardSurface` | `#111116` | AI Reports table container |
| `KpiCardSurface` | `#131318` | AI Reports KPI stat cards |
| `OnSurface` | `#F4F4F7` | Primary text, active segmented pill fill (`18.2:1` contrast on `#0B0B0E`) |
| `OnSurfaceVariant` | `#A8A8B5` | Secondary labels, inactive rail icons (`7.6:1` contrast) |
| `MutedLabel` | `#858594` | Table column headers, subtitles, clock subtext |
| `Outline` | `#4A4A57` | Input field borders, modal borders |
| `OutlineVariant` | `#2C2C36` | Stage/rail/panel 1dp hairline borders |
| `Primary` | `#EF3A47` | Brand crimson (Login CTA, Shield icon, active timeline) |
| `PrimaryBright` | `#FF5B66` | Active rail icon tint, focus border accents |
| `PrimaryContainer` | `#5C1319` | Active nav rail pill background |
| `OnPrimaryContainer` | `#FFDAD9` | High-contrast text inside crimson alert pills (`>11:1` WCAG AAA) |
| `Warning` | `#F5A623` | Amber connecting/paused/unknown accents |
| `WarningText` | `#FDE68A` | High-contrast text inside amber status pills |
| `LiveEmerald` | `#34D399` | Live pulsing indicator dot, online camera dot |
| `LiveEmeraldText` | `#6EE7B7` | `LIVE`, `LIVE · RTSP`, `Just now`, `Granted` pill text |
| `SkyBlueText` | `#7DD3FC` | `LIVE · HLS` / `LIVE · MP4` fallback badge text |

**7 Canonical VMS 2.6 AI Engine Accent Colors:**

| Engine ID | Display Name | Model Tag | Accent Hex |
|---|---|---|---|
| `face` | Face Recognition | `FaceMatch 4.2` | `#FF6F71` |
| `vehicle` | Vehicle & Plate | `ANPR Pro 3.1` | `#E8A54B` |
| `object` | Object Detection | `ObjectSense 5.0` | `#9AA7FF` |
| `ppe` | PPE Compliance | `SafeGear 2.3` | `#C58BFF` |
| `area` | Restricted Area | `ZoneGuard 3.4` | `#FF9FC2` |
| `count` | Object Counting | `LineCount 2.1` | `#B8C4CE` |
| `fire` | Fire & Smoke | `FlameWatch 2.7` | `#EE7A45` |

### 4.2 Typography & Layout Metrics

- **Font Families (Bundle in `res/font/`):**
  - **Display (`FontDisplay`):** `Plus Jakarta Sans` (SemiBold 600, Bold 700, ExtraBold 800) — screen titles, KPI numerals, entity names, button labels.
  - **Body (`FontSans`):** `Inter` (or system Roboto Medium/Regular) — subtitles, metadata, table column headers.
  - **Mono (`FontMono`):** `JetBrains Mono` (Medium 500, SemiBold 600, Bold 700) — `fontFeatureSettings = "tnum"` (**mandatory tabular numerals**) for clocks, bitrates, detections counts, confidence `%`, stepper digits, license plates.
- **TV Safe Overscan Margins:** Outer root container padding **`horizontal = 28.dp`, `vertical = 20.dp`**, inter-pane gap **`16.dp`** (collapses to `0.dp` in Live Solo Fullscreen, `12.dp` in Playback Fullscreen).
- **Corner Radii:**
  - `TvNavRail` & Main Stages: **`26.dp`**
  - Login Split Panels: **`28.dp`**
  - Modals (`SetTimeDialog`): **`30.dp`**
  - AI Reports Table Card: **`20.dp`** · KPI Cards: **`18.dp`** · Table Rows: **`14.dp`** · Segmented Controls & Status Pills: **`CircleShape`** (`50%`)

### 4.3 Android TV D-Pad Focus Elevation System

Every focusable control MUST render an unmistakable 10-foot focus halo matching `vms-tv.html`:

| Focus Tier | Scale on Focus | Border / Halo | Used On |
|---|---|---|---|
| `TvFocusPrimary` | `1.055f` | `2.5.dp` `#FFFFFF` inner ring + `5.dp` `#EF3A47` (`44%` alpha) outer glow + `14.dp` elevation | Nav rail buttons, Login CTA, Stepper `▲`/`▼`, Playback transport buttons |
| `TvFocusSubtle` | `1.045f` | `2.dp` `#FFFFFF` inner ring + `4.5.dp` `#EF3A47` (`38%` alpha) outer glow | Segmented pills (`By Engine`, `24H`, `LIVE`, `All`, `Alerts`), Back button |
| `TvFocusTile` | `1.02f` | `2.5.dp` `#FFFFFF` inner ring + `5.dp` `#EF3A47` (`44%` alpha) outer glow | Live camera grid tiles, Playback video tiles, Timeline scrubber |
| `TvFocusRow` | **`1.007f`** | `2.dp` `#F4F4F7` ring + `4.5.dp` `#EF3A47` (`36%` alpha) halo + `#202029` fill | Full-width AI Reports table rows (**must stay `1.007f` inside `14.dp` horizontal padding so focus glow never clips!**) |

---

## 5. Global Shell & 4-Way D-Pad Spatial Navigation

### 5.1 Root Shell Layout (`MainShell`)

```
+-----------------------------------------------------------------------------+
|  [28dp overscan safe margin, 20dp vertical margin, 16dp horizontal gap]     |
|  +------+  +-------------------------------------------------------------+  |
|  | Rail |  |  Active Screen Content:                                     |  |
|  | 84dp |  |   • LiveView      (Collapsible Sources Panel + Video Wall)  |  |
|  |      |  |   • PlaybackView  (Collapsible Sources Panel + Stage + HUD) |  |
|  | [🛡️] |  |   • AiReportsView (Full-Width Ultra-Minimalist Stage)       |  |
|  |      |  |                                                             |  |
|  | (📡) |  |                                                             |  |
|  | (🕒) |  |                                                             |  |
|  | (✨) |  |                                                             |  |
|  |      |  |                                                             |  |
|  |      |  |                                                             |  |
|  | [🚪] |  |                                                             |  |
|  +------+  +-------------------------------------------------------------+  |
+-----------------------------------------------------------------------------+
```

- **`TvNavRail` (`width = 84.dp`, hidden when `fullscreen == true`):**
  - Top: Brand logo container (`48×48.dp`, `RoundedCornerShape(16.dp)`, `#EF3A47` fill, white `ShieldCheck` icon).
  - Primary Nav Buttons (`56×56.dp`, `RoundedCornerShape(16.dp)`, `12.dp` gap):
    1. **Live** (`Radio` icon) → `Screen.LIVE`
    2. **Playback** (`History` icon) → `Screen.PLAYBACK`
    3. **AI Reports** (`Sparkles` icon) → `Screen.REPORTS`
    - Active state: `#5C1319` (`PrimaryContainer`) fill + `1.dp` `#EF3A47` (`50%`) border + `#FF5B66` icon tint.
  - Bottom: **Sign Out** (`LogOut` icon, `56×56.dp`) → clears session, returns immediately to `LoginScreen` (`isAuthenticated = false`).
  - *(Note: Omit the web-only `Download HTML` button in the native Android APK.)*

### 5.2 Strict Column-Isolated Spatial Navigation & `KEYCODE_BACK` Unwind Stack

Implement Compose `focusGroup()` + explicit `focusProperties { up; down; left; right }` so:
- **Vertical D-Pad (`DPAD_UP` / `DPAD_DOWN`)** stays strictly inside the current vertical column (`Rail` | `Sources Panel` | `Main Stage + HUD`). Never drift sideways from Stage to Rail on `DPAD_UP/DOWN`.
- **Horizontal D-Pad (`DPAD_LEFT` / `DPAD_RIGHT`)** transitions cleanly across columns (`Stage → Panel → Rail` and reverse).
- **`KEYCODE_BACK` / `Escape` Priority Unwind Stack:**
  1. If `AiReportsView` is in an Engine or Camera drill-down → close drill-down (`drillTarget = null`) and **restore focus directly to the exact Overview row that was opened**.
  2. If `Playback` speed menu is open → close speed menu and restore focus to Play/Pause button.
  3. If `Playback` `SetTimeDialog` is open → dismiss dialog.
  4. If `Live` layout options menu is open → close menu.
  5. If Solo Fullscreen tile is active (Live or Playback) → exit Solo Fullscreen back to multi-camera grid.
  6. If Fullscreen is active → exit Fullscreen (reveal `TvNavRail` & header).
  7. If `Playback` sources panel is collapsed → re-open sources panel.
  8. Otherwise (top level) → move focus to `TvNavRail` (second Back press prompts or exits app per Android TV guidelines).

---

## 6. Screen-by-Screen Exact Design & Behavioral Blueprint

### 6.1 Screen 1 — Mandatory Operator Login (`LoginScreen`)

> **HARD REQUIREMENT:** The APK **MUST ALWAYS boot onto `LoginScreen` first** on every fresh cold launch (`isAuthenticated` initializes to `false` in memory; **NEVER** persist auto-login flags in `SharedPreferences` or `DataStore`).

- **Layout:** Two-column responsive split (`maxWidth = 1600.dp`, `24.dp` gap):
  - **Left Card (`420–510.dp`, `RoundedCornerShape(28.dp)`, `#17171C`, `1.dp` `#2C2C36` border):**
    - Brand header: `48×48.dp` `#EF3A47` badge (`ShieldCheck`) + **`VMS APP`** (`18sp` ExtraBold) + `Video Management System` (`12sp` `#A8A8B5`).
    - Heading: **`Welcome Back!`** (`32sp` Display Bold) + `You can login here.` (`15sp` `#A8A8B5`).
    - Error banner (when validation fails): horizontal shake animation (`420ms`), `#5C1319` (`85%`) fill, `CircleAlert` icon + error message.
    - **Username Input** (`56.dp` height, `RoundedCornerShape(16.dp)`, `#1E1E24`, `User` leading icon, pre-filled default: `demo`).
    - **Password Input** (`56.dp` height, `RoundedCornerShape(16.dp)`, `#1E1E24`, `Lock` leading icon, Show/Hide `Eye`/`EyeOff` trailing focusable button `40×40.dp`, pre-filled default: `m1234567`).
    - **Security Verification CAPTCHA** (appears after **`3` consecutive failed credential attempts**):
      - `8`-character code generated from `ABCDEFGHJKLMNPQRSTUVWXYZ23456789` rendered on a Compose `Canvas` (`260×54.dp`) with rotated monospace characters (`#FF5B66` & `#F4F4F7`), bezier distortion lines, noise dots, `New code` refresh button, and uppercase verification input.
    - **Primary Submit CTA (`data-tv-default` — receives initial focus on app launch):** Full-width pill (`56.dp` height, `CircleShape`, `#EF3A47` fill, white bold text **`Login to account`** + `ArrowRight` icon; shows `Signing in…` during `320ms` transition into `LiveView`).
  - **Right Panel (`weight(1f)`, `RoundedCornerShape(28.dp)`, `#09090C`):** High-contrast monitoring showcase artwork (static vector/drawable resource `vms_login_showcase.jpg` extracted from `vms-tv.html` or branded dark control-room visual).

---

### 6.2 Screen 2 — Live View (`LiveView` with `"Dide Negar Main"` Default Wall)

- **Default Initial State on Sign-In:**
  - Active Layout: **`Dide Negar Main`** (`id = "l-didenegar-main"`, pinned at top of Layouts list, tagged `Live feeds`).
  - Formation: **`2×3`** (`3` columns × `2` rows = `6` live video slots populated with `dn-94`, `dn-95`, `dn-98`, `dn-96`, `dn-88`, `dn-60`).
  - Default Stream Quality on Android TV Grid: **`SUB`** (auto-upgrades to **`MAIN`** in Solo Fullscreen; user can switch Grid quality to `MAIN` in Layout Options).
- **Layout Structure:**
  - **Left Collapsible Panel (`300.dp`, `RoundedCornerShape(26.dp)`, `#17171C`):**
    - Mode tabs: `Sources` (`Layouts` / `Cameras` / `Schedules`), `AI Feed`, `PTZ`.
    - **Layouts tab:** Pinned `"Dide Negar Main"` (`2×3`, 6 live cameras) at top, followed by `Layout main didenegar` (`2×2`), `Perimeter & Gate` (`1×2`), `Lobby Focus 1+2` (`1+2`), `Operations Floor 2×3` (`2×3`), `Command Wall 1+5` (`1+5`).
    - **Cameras tab:** Directory grouped by `Dide Negar Main` (all 12 Zagros cameras showing live status pill `LIVE` / `OFF`, IP, and click-to-assign into next empty/selected slot) + facility cameras.
  - **Right Video Stage (`weight(1f)`, `RoundedCornerShape(26.dp)`, `#09090C`):**
    - **Stage Header (`54.dp` min height, hidden in Fullscreen except hover/HUD poke):**
      - Left: Panel open/collapse toggle (`Sources`), layout title (`Dide Negar Main`), formation pill (`2×3`), live clock (`HH:MM:SS`).
      - Right: `Layout Options` button (opens popover menu: **Formation Picker** (`1×1`, `1×2`, `2×2`, `1+2`, `1+3`, `2×3`, `1+5`, `3×3`, `4×4`), **Live Stream Quality (`Sub` / `Main`)**, **Show Tile Details toggle**, **Capture Wall Snapshot**), `Fullscreen` toggle.
    - **Video Wall Grid (`padding = 8.dp`, `gap = 8.dp`):**
      - Supports all 9 formations (`1×1`, `1×2`, `2×2`, `1+2`, `1+3`, `2×3`, `1+5`, `3×3`, `4×4`), including spanning cells (`colSpan`/`rowSpan`).
      - **Each Live Tile (`RoundedCornerShape(16.dp)`, `#09090C`, `TvFocusTile` halo on focus):**
        - Full-bleed `TextureView` bound to `ZagrosStreamPlayer` (`AspectRatioFrameLayout.RESIZE_MODE_ZOOM` / cover in grid, `RESIZE_MODE_FIT` optional in Solo).
        - Top Scrim (`linearGradient` `rgba(9,9,12,0.84) → rgba(9,9,12,0.42) → transparent`, `height = 68.dp`):
          - Top-Left: Camera Name (`14sp` Bold White, 1 line ellipsis) + **Single-Line Telemetry Bar** (`.vms-live-meta`, `maxLines = 1`, `TextOverflow.Ellipsis`, `11sp` Mono `#D4D4DF`): `HH:MM:SS · 3.4 Mbps · 1080p` (compact format in grid; full `YYYY-MM-DD HH:MM:SS · 4.9 Mbps · 2688×1520` in Solo Fullscreen!).
          - Top-Right: Compact Status Badge (`CircleShape`, `10sp` Mono Bold):
            - `LIVE · RTSP` (`#10B981` 22% fill, `#34D399` 55% border, `#6EE7B7` text)
            - `LIVE · HLS` / `LIVE · MP4` (`#0EA5E9` 22% fill, `#38BDF8` 55% border, `#7DD3FC` text)
            - `CONNECTING` (`#F5A623` 20% fill, `#FDE68A` text + `28.dp` crimson spinner)
            - `OFFLINE` (`#EF3A47` 24% fill, `#FFDAD9` text + subtle retry countdown)
        - **Interaction:** Pressing `DPAD_CENTER` / `Enter` on a live tile toggles **Solo Fullscreen** (upgrades that camera to Main HD/2K/4K stream and suspends other 5 tiles to save `MediaCodec` resources); pressing `KEYCODE_BACK` smoothly restores the `2×3` grid!

---

### 6.3 Screen 3 — Synchronized Playback & Set Time Dialog (`PlaybackView`)

- **Layout:** Left collapsible `CameraPanel` (`Layout` / `Camera Tree` directory tabs + `Set Time` CTA + `Clear All`) + Right `Playback Stage` (`RoundedCornerShape(26.dp)`, `#09090C`).
- **Auto-Hiding Playback HUD (`PlaybackHud`, `5s` inactivity fade-out while playing):**
  - Timeline Scrubber Slider (`DPAD_LEFT`/`DPAD_RIGHT` seeks `±10s`, Shift/long-press `±30s`, floating time tooltip badge above thumb).
  - Transport Bar: Rewind `-10s`, Reverse Toggle, Play/Pause (`ref` focus target after confirming time), Forward `+10s`, Speed Selector popup (`0.25×`, `0.5×`, `1×`, `2×`, `4×`, `8×`), `Set Time` button, Motion Overlay toggle, Export Clip progress overlay, Solo Tile toggle, Fullscreen toggle.
- **MANDATORY `SetTimeDialog` & `TvTimeStepper` Specification (Strict User-Verified Rules):**
  - Modal container: `maxWidth = 940.dp`, `RoundedCornerShape(30.dp)`, `#17171C`, `1.dp` `#4A4A57` border, scrim `rgba(0,0,0,0.82)`.
  - Left column: Month/Year Calendar grid (default date `2026-08-19`).
  - Right column: **`From`** (default `08:12`) and **`To`** (default `08:45`) `TvTimeStepper` cards, each showing hint text `"Use ▲ / ▼ buttons"`:
    - **RULE 1 — NON-CLICKABLE, NON-FOCUSABLE DIGIT BOXES:** All 4 numeric display boxes (`From Hour`, `From Min`, `To Hour`, `To Min` — `96×56.dp`, `#09090C`, `30sp` Mono Bold White) **MUST be strictly non-focusable and non-clickable** (`focusable(false)`, no `clickable` modifier, `semantics { liveRegion = LiveRegionMode.Polite }`).
    - **RULE 2 — REVERSED STEPPER POLARITY (USER-CONFIRMED):**
      - **Top `▲` (`ChevronUp`) button (`96×40.dp`, `#282830`)** → **DECREASES value (`delta = -1`)** (`contentDescription = "Decrease From hour"`, etc.)
      - **Bottom `▼` (`ChevronDown`) button (`96×40.dp`, `#282830`)** → **INCREASES value (`delta = +1`)** (`contentDescription = "Increase From hour"`, etc.)
      - Wrap-around modulo arithmetic: Hours `00..23`, Minutes `00..59`.
    - Validation: `To` must be strictly later than `From`; invalid confirmation triggers horizontal shake + crimson error border.

---

### 6.4 Screen 4 — Ultra-Minimalist AI Reports (Overview + Real-Time Per-Engine Drill-Down)

> **STRICT MINIMALISM SCOPE:** **EXCLUDE** all desktop VMS 2.6 complexity: NO engine power/settings drawers, NO camera rule/polygon/counting-line editors, NO multi-parameter search builders, NO bulk selection checkboxes or delete buttons, NO CSV export chrome, and NO dense charts/heatmaps. Focus **exclusively** on live statistics and real-time reports in an ultra-minimalist Material 3 TV table format.

#### 6.4.1 Level 1 — AI Reports Overview (`drillTarget == null`)

- **Full-Width Stage** (`weight(1f)`, `RoundedCornerShape(26.dp)`, `#09090C`, NO side panel!).
- **Top Header Bar (`68.dp`, `paddingHorizontal = 28.dp`, `#17171C` at `72%`, bottom hairline `rgba(255,255,255,0.06)`):**
  - Left: Title **`AI Reports`** (`21sp` Display Bold `#F4F4F7`) + focusable **`● LIVE` / `● PAUSED`** pill (`32.dp` height, pulsing emerald dot when live, amber when paused).
  - Right (only 2 M3 segmented pill controls, `12.dp` gap, `#17171C` container with `4.dp` padding):
    1. Grouping Pivot: **`By Engine`** *(active default: `#F4F4F7` fill, `#0B0B0E` bold text)* | **`By Camera`**
    2. Time Window: **`1H`** | **`24H`** *(default)* | **`7D`**
- **Glanceable KPI Strip (4 non-focusable tonal cards, `padding = 16dp 28dp 14dp`, `12.dp` gap, `#131318`, `RoundedCornerShape(18.dp)`):**
  1. `TOTAL DETECTIONS` — `28sp` Display Bold tabular numeral + `{rate} / hr · {windowLabel}`
  2. `HIGH & CRITICAL` — `28sp` bold (`#FF949B` if `> 0`, else `#F4F4F7`) + `{pct}% of all detections`
  3. `AVG CONFIDENCE` — `28sp` bold (`89.2%`) + `7 active AI engines`
  4. `OBJECTS COUNTED` — `28sp` bold (sum of `count` engine crossings) + `8 / 8 AI cameras online`
  - *Crucial TV UX Rule:* KPI cards are **NOT focusable**, so pressing `DPAD_DOWN` from the header drops directly onto Row 1 of the table!
- **Hero Live Statistics Table (`#111116`, `RoundedCornerShape(20.dp)`, `paddingHorizontal = 28.dp`):**
  - **6 Fluid Proportional Columns** (verified zero horizontal clipping at both `960×540dp` and `1920×1080`):
    - Weights (`> 1120dp` / standard 1080p): `2.25f | 1.55f | 0.90f | 0.80f | 1.55f | 0.95f` (`14.dp` column gap; `+16.dp` left breathing gutter on Col 5!)
    - Compact (`<= 1120dp` / `960dp xhdpi`): `2.40f | 1.35f | 0.85f | 0.80f | 1.60f | 0.95f` (`10.dp` column gap; `+8.dp` left gutter on Col 5!)
    - Exact pixel alignment: Header row horizontal padding = `tbody` horizontal padding + row inner horizontal padding (`30.dp` standard, `22.dp` compact).
  - **Column Definitions:**
    1. `AI ENGINE` *(or `CAMERA`)* — `36×36.dp` tinted rounded-`11dp` icon badge with exact VMS 2.6 geometric vector glyph + Engine Name (`15sp` SemiBold) + Model subtitle (`12sp` `#858594`, e.g., `FaceMatch 4.2`; `LineCount 2.1 · 463 crossed`). In `By Camera`: emerald online dot + Camera Name + Zone.
    2. `DETECTIONS ↓` — `16sp` Mono Bold count + slender `4.dp` proportional progress bar tinted with the engine's color.
    3. `HIGH / CRIT` (right-aligned) — High-contrast crimson pill (`rgba(239,58,71,0.16)`, `#FFDAD9` text) when `> 0`, muted `#6B6B7A` `0` when zero.
    4. `AVG SCORE` (right-aligned) — `14sp` Mono SemiBold (`89%`).
    5. `BUSIEST CAMERA` *(or `PRIMARY ENGINE`)* — Camera name (or colored engine dot + engine name).
    6. `LAST EVENT` (right-aligned) — Live ticking relative time (`Just now` / `4s ago` in `#6EE7B7` when `< 12s`, `#9898A8` otherwise) + subtle `ChevronRight` (`›`) brightening on row focus/hover.
  - **Row Specs:** `minHeight = 61.dp` (`50.dp` on `<= 760dp` height), `6.dp` row gap, alternating `#FFFFFF` `1.8%` tint, `TvFocusRow` (`scale = 1.007f`), **stable LazyColumn `key = { row.id }`** so live emerald tonal sweeps (`1.35s` left-to-right gradient fade) never drop D-pad focus!
- **Contextual Footer Bar (`44.dp`):**
  - Left: Engine color dot + `LATEST` + focused row's latest detection label + `· {Camera} · {Conf}% · {Ago}`.
  - Right: `Select row for live feed · Synced {Ago}`.

#### 6.4.2 Level 2 — Real-Time Per-Engine (& Per-Camera) Reports Drill-Down (`drillTarget != null`)

Triggered immediately when clicking or pressing `DPAD_CENTER` on any Engine row (or Camera row) in Overview:

- **Header (`68.dp`):**
  - Left: Circular `<` Back button (`38×38.dp`, `ChevronLeft`) + Engine tinted icon badge (`34×34.dp`) + Engine Name (`Face Recognition`) & Model (`FaceMatch 4.2`) + `● LIVE / PAUSED` pill.
  - Right: **`All | Alerts · N`** segmented filter pill + **`1H | 24H | 7D`** segmented time window pill.
- **4 Domain-Specific Live KPIs** (computed live from the unified event stream):
  - `face`: `Faces Scanned` · `Recognised (%)` · `Unknown Faces` · `Access Denied`
  - `vehicle`: `Vehicles Scanned` · `Registered (%)` · `Unregistered` · `Avg Confidence`
  - `object`: `Objects Detected` · `High & Critical` · `Most Common` *(text)* · `Avg Confidence`
  - `ppe`: `PPE Violations` · `High & Critical` · `Most Missing` *(text)* · `Avg Confidence`
  - `area`: `Zone Events` · `Intrusions` · `Unknown Persons` · `Avg Dwell Time`
  - `count`: `Objects Crossed` · `Entering (%)` · `Leaving` · `Busiest Line` *(text)*
  - `fire`: `Detections` · `Flame Alerts` · `Peak Area (m²)` · `Avg Confidence`
  - `camera`: `Detections` · `High & Critical` · `Avg Confidence` · `Primary Engine` *(text)*
- **5 Fluid Columns** (`weights = 2.35f | 1.75f | 1.45f | 0.95f | 1.05f`, zero horizontal clipping at `960×540dp` and `1920×1080`):

| Engine | Col 1 (Primary) | Col 2 (Domain Detail) | Col 3 (Context) | Col 4 (Score) | Col 5 (Live Time) |
|---|---|---|---|---|---|
| **`face`** | Circular monogram avatar (`AH` / `?`) + Name + Group | Access pill (`Granted` emerald / `Denied` crimson / `Unknown` amber) | Camera + Zone | `94%` + `38dp` tinted micro-bar | `Just now` (`#6EE7B7`) + `21:37:49` |
| **`vehicle`** | LTR miniature plate chip (`42` · `ب` · `718` \| `11`) + Make + Color dot | `Owner Name · Registered` or `Unregistered` amber pill | Camera + Zone | `91%` + micro-bar | Relative + `HH:MM:SS` |
| **`object`** | Item Name (`Unattended bag`, `Power drill`, `Crowbar`, `Drone`) + `Visible 42s` | Category (`Tool`, `Personal item`, `Electronics`) + `High`/`Critical` pill if `sev >= 3` | Camera + Zone | `88%` + micro-bar | Relative + `HH:MM:SS` |
| **`ppe`** | Circular monogram avatar + Name / `Unknown person` | Missing item (`Hard hat +1`) + **4-dot worn meter** (`● ● ● ○ 3/4 worn`) | Camera + Zone | `90%` + micro-bar | Relative + `HH:MM:SS` |
| **`area`** | Severity dot + Event (`Area intrusion`, `Loitering`, `Tailgating`) + Person | Restricted Zone Name + `Inside 28s` / `Followed in` | Camera + Zone | `92%` + micro-bar | Relative + `HH:MM:SS` |
| **`count`** | Counting Line Name + Object class (`Persons`, `Vehicles`, `Trucks`) | Bold count (`18`) + Directional pill (`↓ Entering` / `↑ Leaving`) | Camera + Zone | `96%` + micro-bar | Relative + `HH:MM:SS` |
| **`fire`** | Severity dot + `Flame detected` / `Smoke detected` + Severity & duration | `2.4 m²` + Spread pill (`Fast` / `Moderate` / `Slow spread`) | Camera + Zone | `95%` + micro-bar | Relative + `HH:MM:SS` |
| **`camera`** | Engine mini icon + Event Label + Engine Name | Domain summary text | Severity pill | `93%` + micro-bar | Relative + `HH:MM:SS` |

- **Real-Time Feed Behavior:**
  - Streams live reports for the selected engine/camera into index `0` (`animateItem()` fade/slide-in + `1.35s` emerald sweep overlay).
  - Unified backend hook: Replace the built-in `2.8s` demo `Flow` generator (`AiTelemetryRepository`) with WebSocket/SSE ingestion from your VMS backend while keeping the exact `AiReportEvent` model and `StateFlow` reducers untouched!
  - Focusing any row updates the bottom footer strip (`#{seq} · {label} · {cameraName} · {conf}% · {HH:MM:SS}` | `{N} reports · Live {Ago}`).
  - Pressing **`KEYCODE_BACK`** or clicking `<` closes the drill-down and restores focus directly onto the originating Overview row.

---

## 7. Android Studio Project Setup & Drop-In Configuration Files

### 7.1 Recommended Module & Package Structure

```text
vms-tv-android/
├── gradle/libs.versions.toml
├── settings.gradle.kts
├── build.gradle.kts
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/
        │   ├── drawable/tv_banner.png              # 320×180dp Android TV launcher banner
        │   ├── font/                               # Plus Jakarta Sans, Inter, JetBrains Mono
        │   ├── raw/didenegar_ca.pem                # DideNegar corporate root CA certificate
        │   └── xml/network_security_config.xml     # Private CA trust for *.prod.didenegar.local
        └── java/local/didenegar/vmstv/
            ├── MainActivity.kt                     # Single-activity TV entry, KEYCODE_BACK router
            ├── VmsApp.kt                           # Application + Hilt root
            ├── data/
            │   ├── ZagrosCameraRegistry.kt         # All 12 Zagros cameras (25 UUIDs) + URL builder
            │   ├── LiveLayoutCatalog.kt            # "Dide Negar Main" 2×3 pinned default + 9 formations
            │   ├── PlaybackCatalog.kt              # Playback layouts, camera tree, clock engine
            │   └── AiTelemetryRepository.kt        # Unified event store + 7 VMS 2.6 engine schemas
            ├── network/
            │   ├── ZagrosHttpClient.kt             # OkHttpClient with @raw/didenegar_ca TrustManager
            │   └── ZagrosStreamPlayerManager.kt    # Media3 RTSP→HLS→fMP4 player pool + Solo upgrade
            ├── ui/
            │   ├── theme/VmsTheme.kt               # Exact M3 dark obsidian tokens & typography
            │   ├── components/
            │   │   ├── TvNavRail.kt                # 84dp persistent rail
            │   │   ├── TvFocusModifiers.kt         # 4-tier focus elevation & column isolation
            │   │   └── AiEngineIcons.kt            # Exact 7 VMS 2.6 geometric vector icons
            │   ├── login/LoginScreen.kt            # Mandatory boot login + 3-fail Canvas CAPTCHA
            │   ├── live/
            │   │   ├── LiveView.kt                 # Sources panel + 2×3 live wall + Solo fullscreen
            │   │   └── LiveCameraTile.kt           # TextureView + single-line telemetry + status badge
            │   ├── playback/
            │   │   ├── PlaybackView.kt             # Multi-camera playback stage + auto-hiding HUD
            │   │   └── SetTimeDialog.kt            # Non-clickable digits + reversed ▲(-1)/▼(+1) steppers
            │   └── reports/
            │       ├── AiReportsScreen.kt          # Overview (By Engine/Camera) + Drill-down router
            │       └── EngineLiveFeedView.kt       # Real-time 5-col per-engine reports stream
            └── viewmodel/
                ├── AuthViewModel.kt
                ├── LiveViewModel.kt
                ├── PlaybackViewModel.kt
                └── AiReportsViewModel.kt
```

### 7.2 `app/build.gradle.kts` (Android 9–14 Verified Dependencies)

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "local.didenegar.vmstv"
    compileSdk = 34

    defaultConfig {
        applicationId = "local.didenegar.vmstv"
        minSdk = 28          // Android 9.0 (Pie)
        targetSdk = 34       // Android 14
        versionCode = 1
        versionName = "2.6.0-tv"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)

    // Jetpack Compose + Android TV Material 3
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.tv:tv-foundation:1.0.0-alpha11")
    implementation("androidx.tv:tv-material:1.0.0")

    // AndroidX Media3 (RTSP + fMP4 HLS + Progressive MP4 + OkHttp TLS)
    val media3 = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-datasource-okhttp:$media3")
    implementation("androidx.media3:media3-ui:$media3")

    // Networking & Image Loading
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
```

### 7.3 `AndroidManifest.xml` (Android TV Leanback + Network Security)

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

    <!-- Android TV declaration -->
    <uses-feature android:name="android.software.leanback" android:required="true" />
    <uses-feature android:name="android.hardware.touchscreen" android:required="false" />

    <application
        android:name=".VmsApp"
        android:allowBackup="false"
        android:banner="@drawable/tv_banner"
        android:hardwareAccelerated="true"
        android:label="VMS APP"
        android:networkSecurityConfig="@xml/network_security_config"
        android:supportsRtl="false"
        android:theme="@style/Theme.VmsTv">

        <activity
            android:name=".MainActivity"
            android:configChanges="keyboard|keyboardHidden|navigation|screenSize|smallestScreenSize|screenLayout|orientation"
            android:exported="true"
            android:launchMode="singleTask"
            android:screenOrientation="landscape">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

### 7.4 Reference Media3 RTSP → HLS → fMP4 Player Factory (`ZagrosStreamPlayerManager.kt`)

```kotlin
@OptIn(UnstableApi::class)
fun buildZagrosMediaSource(
    camera: LiveCameraSpec,
    quality: StreamQuality,
    isSoloFullscreen: Boolean,
    tier: StreamTier,
    okHttpClient: OkHttpClient
): MediaSource {
    val httpFactory = OkHttpDataSource.Factory(okHttpClient)
    return when (tier) {
        StreamTier.RTSP -> {
            val uri = camera.rtspUrl(quality, isSoloFullscreen, withAudio = false)
            RtspMediaSource.Factory()
                .setForceUseRtpTcp(true)        // Mandatory on LAN / corporate firewalls
                .setTimeoutMs(6_000L)
                .createMediaSource(MediaItem.fromUri(uri))
        }
        StreamTier.HLS_FMP4 -> {
            // Mandatory &mp4=h264 parameter — bare MPEG-TS HLS times out on 5/6 Zagros cams
            val uri = camera.hlsUrl(quality, isSoloFullscreen)
            HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(MediaItem.fromUri(uri))
        }
        StreamTier.HTTP_FMP4 -> {
            val uri = camera.mp4Url(quality, isSoloFullscreen)
            ProgressiveMediaSource.Factory(httpFactory)
                .createMediaSource(MediaItem.fromUri(uri))
        }
    }
}
```

---

## 8. Android Studio Import & Live Deployment Checklist

### 8.1 Importing This M-DIS File into Google Android Studio
1. Open **Google Android Studio** (`Ladybug 2024.2+` or newer) → **New Project → Android TV → Empty Activity** (`minSdk = 28`, Kotlin DSL).
2. Copy this `VMS_TV_ANDROID_M-DIS.md` file into your project root (`docs/VMS_TV_ANDROID_M-DIS.md`) alongside `res/raw/didenegar_ca.pem` (obtained from Dide Negar DevOps for `CN = Didenegar Certificate Authority`).
3. If using **Gemini in Android Studio** (or any AI coding agent inside Android Studio), attach `VMS_TV_ANDROID_M-DIS.md` and prompt:
   > *"Implement the complete Android TV application strictly following `VMS_TV_ANDROID_M-DIS.md` — exact colors, spacing, mandatory Login first, Live View with `"Dide Negar Main"` 2×3 Media3 RTSP/HLS player, Playback with non-clickable digits and reversed ▲(-1)/▼(+1) time steppers, and Ultra-Minimalist AI Reports with real-time per-engine drill-down."*
4. Ensure the Android TV device / emulator is on the corporate LAN/VPN where `zagros.prod.didenegar.local` resolves (verify DNS or LAN DHCP before launch).
5. Build & deploy via ADB:
   ```bash
   ./gradlew assembleDebug
   adb connect <ANDROID_TV_IP>:5555
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

### 8.2 Release Acceptance Verification Checklist (Android 9–14)
- [ ] **Boot Security:** Cold-launching or force-stopping and reopening the APK ALWAYS opens `LoginScreen` first (`demo` / `m1234567`, CAPTCHA on 3rd failed login).
- [ ] **Live 2×3 Wall (`Dide Negar Main`):** All 6 Zagros feeds connect via `LIVE · RTSP` (`?video=h264`, zero audio-track crashes on `Main Workspace` `L16/8000` or `Dev-Hall 2 Sub` `PCMA/16000`), using Sub-streams in 2×3 grid to stay well within Android TV `MediaCodec` limits.
- [ ] **TLS / HLS Fallback:** Disabling RTSP port `8554` seamlessly falls back to `LIVE · HLS` (`?src=<uuid>&mp4=h264`) over HTTPS using `didenegar_ca.pem` with zero `SSLHandshakeException`.
- [ ] **Solo Fullscreen Upgrade:** Pressing `DPAD_CENTER` on any tile releases the other 5 players and upgrades that tile to its Main `1080p`/`2K`/`4K` stream; pressing `KEYCODE_BACK` restores the 2×3 live wall cleanly.
- [ ] **Playback Set-Time Stepper:** Hour/Minute digit boxes cannot receive focus or clicks; top `▲` decreases (`-1`), bottom `▼` increases (`+1`).
- [ ] **AI Reports Minimalism & Live Feed:** Overview (`By Engine` / `By Camera`, `1H / 24H / 7D`, `LIVE / PAUSED`) fits all 6 columns with zero horizontal clipping at `960×540dp` and `1920×1080`; clicking any of the 7 AI engines opens its real-time 5-column live reports feed; `KEYCODE_BACK` restores focus to the exact engine row.
- [ ] **Pure D-Pad Operation:** 100% of screens operable using ONLY an Android TV remote (`UP`, `DOWN`, `LEFT`, `RIGHT`, `CENTER/OK`, `BACK`) with zero focus traps.
