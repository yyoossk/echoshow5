# Dashboard page source

`index.html` in this folder is the READABLE source of the dashboard
page. The app ships a minified copy as its asset:

- Source (edit this): `dashboard-src/index.html`
- Shipped asset (generated, do not edit): `app/src/main/assets/dashboard/index.html`
- Minifier: `dashboard-src/minify.js` (Node, no dependencies)
- Smoke test: `dashboard-src/smoke.js` (jsdom)

Regenerate the asset after every page change:

```sh
node dashboard-src/minify.js
NODE_PATH=<path to a node_modules containing jsdom> node dashboard-src/smoke.js app/src/main/assets/dashboard/index.html
```

The minifier is conservative (it preserves source newlines so
automatic semicolon insertion can never change, and emits strings,
template literals and regexes verbatim) and it verifies its own
work: the minified script must re-tokenize to the exact token
stream of the source, or it writes nothing and fails. The smoke
test loads the page in jsdom with fetch stubbed and asserts the key
functions exist, screen switching works, and the round-4 behaviours
(minimal news parsing, radar tile culling, transform-only wave
animation) behave.
