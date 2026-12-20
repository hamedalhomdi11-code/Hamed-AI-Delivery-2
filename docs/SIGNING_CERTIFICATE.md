# Hamed AI Delivery 2 — Release signing certificate

This file records the public certificate identity only. It does not contain the private keystore, passwords, or private key.

- Alias: `hamed-ai-delivery-2-release`
- Key algorithm: RSA 4096-bit
- Certificate signature: SHA384withRSA
- SHA-1 fingerprint: `36:7C:67:2E:6B:4C:4B:02:68:77:CB:E3:26:DE:03:FB:0C:4F:B6:FC`
- SHA-256 fingerprint: `7D:D1:A8:E9:3F:5A:38:CD:7A:62:AD:C9:FF:88:C5:D6:E6:B4:A3:4B:94:F2:AA:11:E1:E3:AB:D0:38:C2:E5:85`

## Security

The private signing keystore and its passwords must never be committed to this repository. Configure them as GitHub Actions repository secrets:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Keep at least two offline backups of the encrypted keystore archive and its recovery passphrase in separate secure locations. A certificate fingerprint alone cannot sign app updates or recover the private key.
