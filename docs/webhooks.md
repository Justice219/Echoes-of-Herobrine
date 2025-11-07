# Echoes Webhooks & External Automations

Echoes can emit lightweight JSON webhooks any time a manifestation completes or a shrine ritual succeeds. This is off by default—no network traffic occurs until you provide one or more HTTPS endpoints in the config file.

## Enabling Webhooks

1. Open `config/echoes-of-herobrine.json`.
2. Add endpoint URLs to the `webhookEndpoints` array. Example:

```json
{
  "globalIntensity": 1.0,
  "shrineEnabled": true,
  "moduleToggles": {},
  "webhookEndpoints": [
    "https://example.com/hooks/echoes",
    "http://localhost:5050/herobrine"
  ]
}
```

Endpoints should accept `POST` requests with a `Content-Type: application/json` body. Timeouts are 5 seconds; failures are logged but never crash the server.

## Payload Schema

Every webhook shares the same envelope:

```json
{
  "type": "manifestation.completed",
  "timestamp": "2025-01-05T17:32:44.102Z",
  "payload": { ... }
}
```

### Manifestation Payload

`type`: `manifestation.completed`

```json
{
  "module": "herobrine:echoes/encounters/apparition_candle_flicker",
  "persona": "watcher",
  "phase": "seeding",
  "sandbox": false,
  "actor": "Server",
  "player": "Justice2x",
  "dimension": "minecraft:overworld"
}
```

### Shrine Payload

`type`: `shrine.triggered`

```json
{
  "ritual": "herobrine:canon_shrine",
  "player": "Justice2x",
  "dimension": "minecraft:overworld",
  "x": -120,
  "y": 70,
  "z": 342
}
```

## Sample Consumer

Simple Node.js listener that logs payloads or forwards them to Discord:

```js
import express from "express";

const app = express();
app.use(express.json());

app.post("/hooks/echoes", (req, res) => {
  const { type, payload } = req.body;
  console.log(`[EchoesWebhook] ${type}`, payload);
  // TODO forward to Discord, OBS overlays, etc.
  res.sendStatus(204);
});

app.listen(5050, () => console.log("Echoes webhook listener on :5050"));
```

Run with `node listener.mjs`, then set `http://localhost:5050/hooks/echoes` in the config to start receiving events.
