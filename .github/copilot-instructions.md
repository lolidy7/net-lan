# Copilot Build Plan — JavaFX LAN Device Scanner (mDNS + SSDP)

## Objective
Build a cross-platform **JavaFX** desktop app that discovers devices on the **local network** using **Service Discovery Protocols** only: **mDNS (Bonjour)** and **SSDP (UPnP)**. Show results live in a table, with export and basic settings.

## Non-Goals
- No brute-force port scanning, password guessing, or remote control.
- No cloud sync; everything runs locally.
- Only discovery within the active LAN/subnet.

## Tech Stack
- Java 17+
- JavaFX (controls, fxml optional)
- Gradle
- Libraries: 
  - **JmDNS** `org.jmdns:jmdns:3.5.8` (mDNS)
  - **Cling** `org.fourthline.cling:cling-core:2.1.2`, `org.fourthline.cling:cling-support:2.1.2` (SSDP)
- Logging: SLF4J + simple backend (or java.util.logging)

## Target UX (at a glance)
- Title: **LAN Device Scanner**
- Toolbar: **Interface** selector, **Scan Now**, **Auto Scan** toggle, **Export**, **Settings**
- Main: Table of devices (Name/Hostname, IPs, Protocols, Service Types, First Seen, Last Seen, Status)
- Details pane (on row select): full service info (TXT attrs, SSDP LOCATION/SERVER), quick actions (Open URL, Copy IP)
- Status bar: interface/subnet, discovery state, device count

---

## Step-by-Step Tasks (do these in order)

### 1) Project wiring
- [ ] Add dependencies (JmDNS + Cling) to Gradle.
- [ ] Create packages:
  - `app.ui` (JavaFX app, controllers, views)
  - `app.discovery` (mDNS/SSDP workers, registry)
  - `app.model` (Device/Service entities)
  - `app.util` (net utils, OUI/vendor lookup placeholder, export)
- [ ] Add a basic JavaFX launcher window to verify the app runs.

### 2) Data model
- [ ] `Device`:
  - id (stable key), hostnames, ipv4/ipv6 list, mac (optional), vendor (optional)
  - firstSeen, lastSeen, status: NEW | ONLINE | STALE | REMOVED
  - services: `List<Service>`
- [ ] `Service`:
  - protocol: MDNS | SSDP
  - type (e.g., `_airplay._tcp`, `urn:schemas-upnp-org:device:MediaRenderer:1`)
  - instance/name, attributes (TXT map), location URL (if any), server/banner
- [ ] `MergeRules` docstring: how to combine signals for the same device (IP match > hostname similarity > URL host match).

### 3) Discovery engine (orchestration)
- [ ] `DiscoveryManager` (singleton/service):
  - Holds `ExecutorService`
  - Starts/stops protocol workers
  - Emits events: `DEVICE_ADDED`, `DEVICE_UPDATED`, `DEVICE_REMOVED`
  - Maintains an in-memory `DeviceRegistry` with TTL/expiry handling

### 4) mDNS worker
- [ ] `MdnsWorker`:
  - Join multicast, browse `_services._dns-sd._udp.local` then expand discovered types
  - Actively browse common types (http/printer/airplay/chromecast/etc.)
  - Parse PTR→SRV→A/AAAA and TXT; push `Service` entries to `DiscoveryManager`
  - Respect TTLs; schedule refresh without spamming

### 5) SSDP worker
- [ ] `SsdpWorker`:
  - Send periodic `M-SEARCH` (ST: `ssdp:all`, MX ~1–2)
  - Listen for `NOTIFY`/responses; parse `LOCATION`, `USN`, `ST`, `SERVER`
  - Fetch/parse minimal device description if cheap (optional; timeout small)
  - Rate-limit queries; back off on errors

### 6) Deduplication, merge & freshness
- [ ] Implement `DeviceRegistry` merge:
  - Key primarily by IP; fallback to USN/instance for multi-IP devices
  - Merge service lists without duplicates
- [ ] TTL strategy:
  - mDNS: honor record TTLs; SSDP: use `CACHE-CONTROL: max-age`
  - Mark **STALE** when expired but not yet re-seen; **REMOVED** on cleanup
- [ ] Emit events for UI updates

### 7) UI — main scene
- [ ] JavaFX `TableView<Device>` with columns:
  - Name/Hostname | IPs | Protocol badges | Service types | First seen | Last seen | Status
- [ ] Search/filter box (name, IP, service type)
- [ ] Details pane (split view or drawer) showing selected device’s services and raw fields
- [ ] Visual cues: highlight newly added rows briefly; dim stale rows

### 8) Threading & responsiveness
- [ ] All discovery runs off the JavaFX thread
- [ ] Use `Platform.runLater` or `ObservableList` updates for the table
- [ ] Graceful shutdown of workers on app exit

### 9) Interface selection
- [ ] Enumerate active network interfaces and show in a ComboBox
- [ ] Switching interface restarts discovery on the new subnet
- [ ] Status bar shows selected NIC, subnet, gateway

### 10) Export & import
- [ ] Export current registry to **JSON** (rich) and **CSV** (tabular)
- [ ] Include timestamp, interface metadata
- [ ] Optional: import JSON snapshot for demo/testing

### 11) Settings
- [ ] Persisted settings (simple JSON/properties):
  - Enable/disable mDNS / SSDP
  - Intervals/backoff values
  - Auto-scan toggle & cadence
  - Optional MAC/vendor enrichment (only for IPs already discovered; no ARP sweep)

### 12) Logging & diagnostics
- [ ] Log panel (collapsible) with rate-limited discovery events
- [ ] “Copy diagnostics” button (redact private TXT values unless user opts in)

### 13) Error handling
- [ ] Detect multicast join failures; show actionable hints (firewall/VPN/guest Wi-Fi)
- [ ] Recover from interface changes (Wi-Fi toggled, cable unplugged)
- [ ] Defensive parsing of malformed SSDP/mDNS messages

### 14) Testing
- [ ] Unit tests: mDNS record parsing, SSDP header parsing, merge logic, TTL expiry
- [ ] Tests using recorded sample packets or fixtures
- [ ] Snapshot tests for JSON/CSV export shape

### 15) Packaging & delivery
- [ ] Create platform bundles with `jpackage` (Win/macOS/Linux)
- [ ] README: prerequisites, firewall notes, troubleshooting
- [ ] Short architecture diagram + data model in docs

---

## Acceptance Criteria (demo script)
1. Launch app → first devices appear within **2–3s**; table updates live.
2. Toggle mDNS/SSDP and see matching changes.
3. Switch network interface; discovery restarts on the new subnet.
4. Disconnect a device → it becomes **STALE** then disappears after TTL.
5. Export JSON/CSV; contents match the table and validate.
6. Open a device’s `LOCATION`/URL from the details pane in the default browser.

---

## Fallback (if dependencies can’t be resolved)
- If JmDNS/Cling fail to download, generate minimal **pure-Java** workers:
  - mDNS: UDP multicast to `224.0.0.251:5353` querying `_services._dns-sd._udp.local`, parse PTR/SRV/TXT minimally.
  - SSDP: UDP `M-SEARCH` to `239.255.255.250:1900`, parse response headers.
- Keep the same `DiscoveryManager` API so UI code doesn’t change.

