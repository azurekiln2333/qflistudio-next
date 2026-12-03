# Preview HTTP proposal — December 3, 2026

Status: owner review draft, not a freeze. Authority remains `9e74ae6`.
This closes the HTTP spelling gap in design section 10 without new request or
result keys. Web and Core must review it before adoption.

## Health exchange

- `bridgeToken` and `frontToken` each encode 32 independent CSPRNG bytes as
  exactly 64 lowercase hexadecimal characters. Never reuse a token across sessions.
- Health is `GET /__qfli/health` on the selected `127.0.0.1` listener and port.
  Send one `X-QFLI-Preview-Token` header whose value is the corresponding token.
  Do not put the health credential in the query, body or cookie.
- Success is HTTP 200 with exact ASCII body `qfli-preview/1\n`, media type
  `text/plain; charset=utf-8`, and `Cache-Control: no-store`. No redirect is
  followed and no token is echoed. The verifier checks status and exact body;
  media-type parameters may be parsed case-insensitively as HTTP metadata.
- Missing, repeated, malformed or unequal token headers fail with a non-200
  response and disclose no file or credential. Health does not enable CORS.
  Health requests and responses stay within `startupTimeoutMs` and use a
  bounded response reader. A caller never substitutes a cached response.
- In Nginx mode, the exact health location validates `frontToken`, then proxies
  to the fixed bridge health endpoint with `X-QFLI-Preview-Token: bridgeToken`.
  It replaces the incoming credential; it never forwards the front token to
  the bridge. Only the bridge's successful health response reaches the probe.
  The config disables caching and redirects on this route. This verifies the
  live front and bridge together rather than returning a synthetic ready page.
- Direct mode probes the bridge with `bridgeToken`. Note's bridge health may
  succeed before the HTML artifact arrives; `preview-ready` still waits for
  the validated/imported document required by section 10.

The protected Nginx config is written only by Next. Web reads it and starts the
inventoried Nginx binary. Existing app-only `__webforge/health` conventions are
not aliases for this shared contract.

## Entry URL and resources

- `bridgeBasePath` is exactly `/` + `bridgeToken` + `/`.
- For Web, append the canonical source `entry`, encoding each path segment's
  UTF-8 bytes with RFC 3986 percent encoding and uppercase hex; leave only
  ASCII unreserved characters literal and retain `/` only between segments.
  Do not add query, fragment, userinfo, an index guess or a second decoding pass.
- Direct-mode `startURL` uses `http://127.0.0.1:<bridgePort>` plus that path.
  Nginx-mode `startURL` uses its actual `frontPort` and the same tokenized path.
  Next's protected config preserves that path when proxying to the bridge.
  The bridge resolves only the selected immutable project snapshot.
- Note retains its existing `bridgeBasePath + index.html` document mapping
  and `bridgeBasePath + assets/` resource inventory. Its URL does not derive
  from the Markdown entry extension.
- A tokenized route is a bearer URL. The existing `startURL` and
  `bridgeBasePath` result fields therefore contain that credential by design;
  the current phrase "no bridge/front secret" must be narrowed on adoption to
  prohibit separate token fields and the front health token. Consumers redact
  bearer paths from logs, persistence and shared evidence. They validate the
  complete URL against the active session before display.
- Token revocation at terminal cleanup invalidates every route immediately.
  Health and content from an earlier session never make a new session ready.

## Hosted acceptance

Exercise correct/wrong/duplicate health headers, wrong body/status, redirect,
backend unavailable, front bind collision, timeout and stale-token revocation.
Exercise nested/Unicode/space/percent/question/hash entry paths, exact escaping,
and rejection of encoded traversal. Compare direct Note and Nginx Web mappings.
This proposal supplies no green implementation or device receipt.
