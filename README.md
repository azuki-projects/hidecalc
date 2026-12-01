# ShareIt Pro Max

Android local file-sharing app.

- Package: `com.shareit.byjigger`
- App label: ShareIt Pro Max
- Minimum Android: 6.0 (API 23)
- No account or cloud server required.
- Sends photos, videos, music, documents, APKs and other files over a local Wi-Fi network.
- Receiver saves incoming files under **Downloads/ShareIt Pro Max** on Android 10+.

## How to use

1. Connect both phones to the same Wi-Fi network, or connect one phone to the other's hotspot.
2. On the receiving phone, tap **Start receiving** and note the displayed IP and port.
3. On the sending phone, choose files, enter the receiver IP, and tap **Send selected files**.
4. Keep the receiver screen open until the transfer finishes.

## Current implementation notes

This first version uses a direct TCP transfer over the local network (port 8988). Device discovery and Wi-Fi Direct negotiation are not implemented yet; use the receiver's displayed local IP address. It does not use mobile data or upload files to a cloud service. Keep the app open while receiving.