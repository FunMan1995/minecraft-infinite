# Connecting to Minecraft Infinite

Replace `SERVER_IP` with the host running Paper. On this phone that is usually a LAN address (`ip addr` / Wi-Fi settings), not a public IP, unless you forwarded ports.

Default ports come from `.env`: Java `25565` TCP, Bedrock RakNet `19132` UDP, Bedrock NetherNet `19133` UDP (one above the RakNet port). Add the server with port `19132`. Geyser accepts both the older RakNet path and current NetherNet clients.

## Java Edition

1. Multiplayer → Add Server
2. Address: `SERVER_IP:25565` (port optional if it is 25565)
3. Sign in with a Microsoft account if `ONLINE_MODE=true`

Older Java versions can still join through ViaVersion when that plugin is installed.

## Bedrock (phone / Windows)

1. Play → Servers → Add Server (or Friends tab on some builds)
2. Address: `SERVER_IP`
3. Port: `19132`
4. Save and join

You do **not** need a Java copy. Floodgate authenticates the Bedrock Xbox/Microsoft account and shows the player as `.Name`.

LAN: Bedrock may list the server automatically if UDP multicast works. Adding it by IP is more reliable.

## Bedrock (Xbox / PlayStation / Switch)

Add a server with the same IP and UDP port `19132` if that platform allows third-party servers. Console NAT is picky; a VPS with both ports forwarded is more reliable than hosting on a phone.

## NetherNet

Geyser 2.12 speaks both old RakNet and current NetherNet. `signaling.mode` is `hybrid`: built-in signaling on TCP `19132`, plus Geyser's external NXS signaling. Gameplay for NetherNet is UDP `19133` (one above the RakNet port). RakNet gameplay stays on UDP `19132`.

On a phone or Windows Bedrock:

1. Play → Servers → Add Server
2. Address `SERVER_IP`, port `19132`
3. Accept the Minecraft Infinite Rim pack when asked. It only adds a short-range fog (`infinite:rim`) the server turns on while you stand at a seed rim. It does not add a behavior pack or a script. Those cannot run through Geyser because the server is Java.
4. Crossing a rim fades the camera to black for a fraction of a second, then back. That covers the world switch. Java players do not get this fade. They see the next seed's chunks past the rim instead.

Forward UDP `19132`, UDP `19133`, and TCP `19132`. The pack is copied to `data/plugins/Geyser-Spigot/packs/infinite-rim` and `force-resource-packs` is already on, so Bedrock is asked to install it on join.

## Linking Java and Bedrock accounts

Floodgate global linking is on by default (`enable-global-linking: true`). Players can link at https://link.geysermc.org/ so inventories/permissions follow the Java UUID. Local `/linkaccount` stays available.

## Firewall

| Port | Proto | Who |
| --- | --- | --- |
| 25565 | TCP | Java clients |
| 19132 | UDP | Bedrock RakNet |
| 19132 | TCP | Geyser's built-in NetherNet signaling |
| 19133 | UDP | Bedrock NetherNet gameplay |

Do not point Geyser at the same UDP port as query or a voice-chat plugin.
