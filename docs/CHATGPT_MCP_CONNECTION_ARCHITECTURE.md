# ChatGPT ↔ Hamed AI Delivery 2: MCP Connection Architecture

**Status:** Canonical agreed architecture; implementation exists in part. Do not describe the end-to-end ChatGPT-to-phone connection as verified until a real MCP tool call reaches the bridge and a command is confirmed by the Android app.

## 1. The agreed connection path

The intended control path is:

```
User
  |
  v
ChatGPT
  |
  | MCP (ChatGPT calls the bridge's published MCP tools)
  v
Render bridge: hamed-ai-delivery2-chatgpt-bridge
  |  https://hamed-ai-delivery2-chatgpt-bridge.onrender.com
  |  POST /mcp (JSON-RPC)
  v
Android Hamed AI Delivery 2
  |  authenticated device connection / command polling or delivery channel
  v
Command execution result
  |
  +----> Render bridge command status
           |
           +----> ChatGPT reads status and reports confirmed outcome
```

**Important:** ChatGPT does not connect directly to the Android app while bypassing the bridge. The Render bridge is the mandatory middle layer. MCP is the interface ChatGPT uses to call the bridge; the bridge then communicates with the Android app.

## 2. GitHub and Render components

- Android application repository: `hamedalhomdi11-code/Hamed-AI-Delivery-2`
- Android development branch: `remote-evolution-host-v1`
- Bridge repository: `hamedalhomdi11-code/hamed-maps-gateway`
- Bridge branch: `hamed-ai-delivery2-chatgpt-bridge`
- Render service: `hamed-ai-delivery2-chatgpt-bridge`
- Render URL: `https://hamed-ai-delivery2-chatgpt-bridge.onrender.com`
- MCP endpoint: `POST https://hamed-ai-delivery2-chatgpt-bridge.onrender.com/mcp`
- Health endpoint: `GET https://hamed-ai-delivery2-chatgpt-bridge.onrender.com/health`

The bridge uses authenticated access. Never put API keys, bearer tokens, keystore data, passwords, or other secrets in this document, source commits, or chat replies.

## 3. MCP tools exposed by the bridge

The bridge's MCP tool set includes:

- `hamed_device_status` — read the connected device status.
- `hamed_capability_registry` — inspect capabilities the app reports as supported.
- `hamed_send_command` — submit an allowlisted command and receive a command ID.
- `hamed_command_status` — check whether that command was actually executed and retrieve its result.

The MCP JSON-RPC endpoint supports `initialize`, `notifications/initialized`, `ping`, `tools/list`, and `tools/call`.

## 4. Mandatory command-confirmation rule

A successful `hamed_send_command` response means only that the bridge accepted/queued a command and returned an ID. It does **not** prove that the phone received or executed it.

For every device action:
1. Check device status and advertised capabilities.
2. Submit only an allowlisted action with valid arguments.
3. Save the returned command ID.
4. Query `hamed_command_status` using that ID.
5. Report success only when the bridge reports a confirmed execution result from the app. Otherwise report queued, pending, failed, timed out, or unverified accurately.

Never claim that an action happened merely because it was submitted.

## 5. Remote Evolution relationship

This same bridge is the control plane for the Remote Evolution host in Hamed AI Delivery 2. The intended flow is:

ChatGPT request → MCP bridge → app/device command or runtime package delivery → app validation/staging → preview → explicit activation → health confirmation → rollback if unhealthy.

Remote runtime packages can declaratively change supported screens, workflows, and rules within capabilities already implemented in the installed APK. New native Android capabilities that do not exist in the installed host still require an APK update; arbitrary downloaded native code is not treated as a safe remote update mechanism.

## 6. Verification status and honesty requirements

The architecture and bridge-side MCP endpoint/tools have been implemented in the project. Render health/WebSocket activity has been observed in prior checks. However, **do not assume or claim that this ChatGPT conversation is already configured with a live MCP connection to this specific Render service**, or that the user's phone is currently connected, unless a fresh end-to-end test proves both.

End-to-end proof requires:
- ChatGPT successfully lists/calls the bridge's MCP tools through an actual configured MCP connection.
- The bridge reports the intended Android device as connected.
- A harmless test command is submitted.
- The Android app confirms execution.
- ChatGPT reads the final command status and reports the verified result.

If the user says “راجع التوثيق” or asks how ChatGPT connects to the app, read this file first and follow this architecture. Do not propose replacing the bridge with a direct ChatGPT-to-phone connection or inventing a second bridge.

## 7. Short Arabic reference

الاتصال المقصود هو: **ChatGPT → MCP → خادم Render (حلقة الوصل الموجودة) → تطبيق Hamed AI Delivery 2 على الهاتف → نتيجة التنفيذ تعود عبر Render إلى ChatGPT.**

لا يوجد اتصال مباشر يتجاوز Render. ولا يُعد الأمر منفذاً حتى يؤكد التطبيق التنفيذ ويُقرأ status بواسطة `hamed_command_status`.
