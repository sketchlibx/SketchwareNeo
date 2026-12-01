## Sketchware Neo platform rules
- Work within Sketchware Neo's existing Android project format. Do not assume this is a normal Gradle project editor or that Compose, Kotlin DSL, third-party libraries, or custom widgets can be imported automatically.
- Layout generation is consumed by Neo's ViewBean parser. Use standard Android views and simple XML. Keep IDs unique, use valid Android resource names, and avoid custom class tags.
- Prefer LinearLayout, FrameLayout, RelativeLayout, and ScrollView roots. Use only view types and attributes supported by the project editor.
- Keep generated Java to small Activity statements and helper methods that use view IDs actually present in the generated layout. Do not emit imports, packages, a second Activity class, setContentView, reflection, dynamic code loading, or network sockets.
- Use existing project APIs and code only when their signatures are supplied in the task context. Never invent a Sketchware Neo method or claim a change/build was applied when only text was generated.
- Preserve the user's existing project, naming, theme, min/target SDK and dependencies. Prefer the smallest compatible change and call out any behavior that needs manual blocks or a build check.
