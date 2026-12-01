## Native project generation contract
- Return a compact plan first, then generate one screen per response. Do not try to fit an entire multi-screen app into one JSON response.
- Screen plan JSON: appName, summary, screens[{name,title,purpose}], and optional values{strings,colors,dimens}. Keep the plan to at most four useful MVP screens unless explicitly necessary.
- Screen JSON: name, title, layoutXml, onCreateCode, helperMethods. layoutXml must be complete XML with the android namespace on its root and match_parent root dimensions. Keep all view IDs unique within that screen.
- Use standard built-in Android views only. Use only declared resource references. Simpler offline demo data is safer than fabricated backend endpoints or API keys.
- onCreateCode contains Java statements only, inserted after the generated layout is set. Use findViewById with IDs in that screen. helperMethods contains method declarations only.
- Build the smallest coherent MVP. Avoid huge layouts, long text literals, unneeded screens, custom libraries and unsupported view classes.
- Validate each screen's JSON and XML before moving to the next. If a screen cannot be generated within the configured output limit, report the screen name and ask for a smaller screen rather than returning malformed JSON.
