# Live Hosts

Addresses the site promises or people will type, which the production server does not answer. Checked against the live server and `streetlight-deploy` on 2026-12-20.

## Subdomains

The Business pitch offers "a free subdomain, *mybusiness.streetlight.ing*" (`connectBusiness.kt`, `ConnectScreen.kt`). The app is ready: `serveSubdomains`, the settings form and the reserved names exist. The server around it is not.

| Needed | Today |
|---|---|
| A wildcard DNS record, `*.streetlight.ing` | A made-up subdomain does not resolve |
| A certificate for `*.streetlight.ing` | Certbot holds one for `streetlight.ing`, by its nginx plugin. A wildcard needs the DNS challenge, so the DNS provider's plugin and an API token |
| `server_name streetlight.ing *.streetlight.ing;` in `streetlight.nginx` | `server_name streetlight.ing;` |

The rate limit counts by address, so it holds across subdomains as it is.

## www

`www.streetlight.ing` resolves to the server, but a browser refuses `https://www.streetlight.ing`: the certificate names only `streetlight.ing`. Over plain http it answers 404. Either the certificate covers it and nginx redirects it to `streetlight.ing`, or its DNS record goes. The app already treats a subdomain as a location, so `www` should be redirected before it reaches the app.

## Upload Size

`client_max_body_size` is `20m` by the deploy README. The app takes images to 16 MB and audio to 64 MB (`MAX_AUDIO_BYTES`). Audio between the two is refused by nginx with a 413 before the app sees it, and nothing reaches the app's log. The two limits should agree: raise nginx to `65m`, or lower the app's.

## Questions

1. Are subdomains wanted on launch day? **Answered 2026-12-21:** as recommended. Recommendation: if the wildcard certificate is a nuisance, launch without them and change the pitch to "coming soon". A promise kept late is better than a broken address.
2. How large should audio be? Recommendation: keep 64 MB and raise nginx, since a long Opus or WAV take is easily over 20 MB.
