# Sketchware Neo `.swb` — Complete Project Generation Guide

**Purpose of this document:** a complete, self-contained reference so that any AI system (not just this
one) can generate a genuinely valid, restorable, working Sketchware Neo project `.swb` file — including
project metadata, app icon, screens/layouts, and visual-block logic — without needing to reverse-engineer
anything from scratch. Everything below is either directly confirmed from real decrypted Sketchware Neo
projects and real generated-Java output, or explicitly marked as unconfirmed so it is never silently
assumed. Treat unconfirmed items as **do not use** until independently verified.

---

## PART 1 — What a `.swb` file actually is

A `.swb` is a plain ZIP archive (no special magic beyond standard ZIP), no directory entries, using
`DEFLATE` compression. It contains:

```
project                                  ← project metadata (encrypted)
data/                                    ← everything about the project's screens/logic/resources
resources/ (optional)                    ← bundled images/sounds/fonts (only if the project uses any)
local_libs/ (optional)                   ← bundled AAR/JAR libraries (only if the project uses any)
```

### Encryption (applies to exactly 6 files)
`project`, `data/file`, `data/view`, `data/logic`, `data/resource`, `data/library` are encrypted with:
- Algorithm: **AES-128, CBC mode, PKCS5Padding**
- Key: the literal ASCII bytes of the string `sketchwaresecure` (16 bytes)
- IV: the **same** 16 bytes reused as the IV
- No Base64 — the raw cipher bytes are written directly as the file's content
- Encryption happens **after** JSON-serializing the content to a string

**Every other file in the archive is plain, unencrypted text/JSON.**

### Minimum file set required for a valid project
```
project
data/project_config
data/build_config
data/file
data/view
data/logic
data/resource
data/library
data/permission
data/local_library
data/proguard
data/proguard-rules.pro
data/stringfog
data/command
data/service                                          (present but empty — do not omit)
data/java                                              (present but empty, top-level — do not omit)
data/Injection/androidmanifest/activity_launcher.txt   (plaintext — see Part 6)
```
Do **not** include `data/compile_log` or any build output (final `AndroidManifest.xml`, `.gradle` files,
compiled `.class`/`.dex`) — none of these belong in a `.swb`; Sketchware Neo generates them fresh at build
time from the files above.

---

## PART 2 — Project identity: name, package, version

`project` (root file, encrypted) — a flat JSON object:
```json
{
  "sc_id": "999",
  "my_sc_pkg_name": "com.example.myapp",
  "my_ws_name": "MyApp",
  "my_app_name": "My App",
  "sc_ver_code": "1",
  "sc_ver_name": "1.0",
  "sketchware_ver": 150,
  "my_sc_reg_dt": "20260901000000",
  "isIconAdaptive": false,
  "custom_icon": false,
  "color_accent": -9801044.0,
  "color_primary": -9801044.0,
  "color_primary_dark": -9801044.0,
  "color_control_highlight": -2105089.0,
  "color_control_normal": -9801044.0
}
```
- `sc_id` can be **any placeholder value** — Sketchware Neo always replaces it with a freshly allocated
  local id the moment the file is restored. Never rely on this value surviving import.
- `my_sc_pkg_name` = the Android package name (e.g. `com.example.myapp`)
- `my_ws_name` = internal workspace name (usually same as app name, no spaces)
- `my_app_name` = the display name shown under the launcher icon
- Colors are signed 32-bit ARGB integers; the values above are a safe, real, working default theme.

---

## PART 3 — App icon

The app icon is stored as a real image file plus its "icon designer" state, under:
```
data/files/app-icon/app_icon.png     ← the actual icon image (any valid PNG)
data/files/app-icon/data.json        ← icon designer parameters
```
`isIconAdaptive` in the `project` file controls whether this is treated as an Android adaptive icon
(foreground/background layers) or a plain legacy icon. For a simple, safe default: set
`isIconAdaptive: false`, `custom_icon: true` if you are bundling a custom icon file, and provide a square
PNG (any reasonable resolution — 512×512 is a safe, common choice) at `data/files/app-icon/app_icon.png`.

If no custom icon is provided, `custom_icon: false` and Sketchware Neo will use its own default icon —
this is the simplest safe choice if icon design isn't part of the request.

*(The exact full JSON schema of `data.json`'s icon-designer parameters — background style, scale,
rotation, corner radius, texture, etc. — was observed to exist but not fully captured field-by-field in
this investigation. If a specific custom icon look is required beyond "use this PNG as a plain icon", this
is the one area to verify further before relying on it.)*

---

## PART 4 — Screens (Activities)

Every screen is registered in `data/file` (encrypted), one JSON object per line, under an `@activity`
section header:
```
@activity
{"fileName":"main","fileType":0,"keyboardSetting":0,"options":0,"orientation":0,"theme":-1}
{"fileName":"second","fileType":0,"keyboardSetting":0,"options":0,"orientation":0,"theme":-1}
@customview
```
- `fileType`: `0` = normal Activity (the only type that gets a compiled Java class — see below)
- `options`: `0` is a safe default
- `orientation`: `0` = unspecified/default
- `theme`: `-1` = no theme override

### Naming rule (exact, confirmed)
A screen's `fileName` (lowercase, e.g. `"main"`) determines its generated names:
- Java class name: `MainActivity` (capitalize first letter, append "Activity")
- Java file: `MainActivity.java`
- Layout XML file: `main.xml` (**not** Android Studio's `activity_main.xml` convention)

### Custom Views get NO compiled Java class
If `fileType = 1` (Custom View), Sketchware Neo's own naming function returns an empty string for the
Java class name, so no Java is ever generated or compiled for it — it becomes a pure `res/layout/*.xml`
resource, meant to be reused inside other screens via an `<include>` tag. Do not attempt to add logic to a
Custom View screen; it has no backing class to attach it to.

### Which screen is the launcher
```
data/Injection/androidmanifest/activity_launcher.txt
```
This plaintext file's entire content is the literal `fileName` (not the Java class name) of the launcher
screen, e.g. just the text `main`. This is the *only* mechanism that determines the launcher — there is no
other computed rule.

---

## PART 5 — Layouts (widgets and their properties)

`data/view` (encrypted): one JSON object per line, sectioned by `@<fileName>.xml`. **Every screen also
needs a second section, `@<fileName>.xml_fab`**, containing exactly one extra widget: a floating action
button that is not part of the visible layout tree (confirmed present on every real screen examined,
including Custom Views) — include it by default even if unused:
```json
{"id":"_fab","type":16,"parentType":-1,"layoutGravity":85,
 "marginLeft":16,"marginTop":16,"marginRight":16,"marginBottom":16, ...other defaults...}
```
(this one has no `"parent"` key at all)

### Full widget schema (every field always present on every widget)
```
id            — unique text identifier within this screen, e.g. "button1", "titleText"
parent        — the id of the containing widget, or the literal string "root" for the top-level widget
parentType    — 0 for normal widgets
parentAttributes — {} (empty object)
index         — 0-based position among its siblings
preIndex      — same value as index
preParentType — 0
preId         — same value as id (for every widget except the disconnected _fab, which omits it)
customView    — "" (or the name of a Custom View screen being included here)
convert       — the actual Android widget class name, e.g. "LinearLayout", "TextView", "Button"
inject        — "" (raw extra XML attributes, rarely needed)
enabled       — 1
clickable     — 1 if the widget should respond to taps, else 0
alpha         — 1.0
scaleX, scaleY — 1.0
translationX, translationY — 0.0
type          — a numeric widget-type code (see table below)
checked, choiceMode, dividerHeight, firstDayOfWeek, indeterminate, max, progress,
progressStyle, spinnerMode, adSize, adUnitId  — leave at their listed safe defaults unless the
                                                 widget specifically needs them
layout        — { ... layout properties, see below ... }
text          — { ... text properties, see below, present even on non-text widgets ... }
image         — { "rotate": 0, "scaleType": "CENTER" }
```

**`layout{}`:**
```
width, height     — -1 = match_parent, -2 = wrap_content, or a specific pixel number
orientation       — 1 = vertical, 0 = horizontal, -1 = not applicable (only meaningful for layout containers)
gravity           — how this container aligns ITS OWN children (standard Android gravity int; 17 = center)
layoutGravity     — how this widget aligns within ITS PARENT
weight, weightSum — for proportional sizing inside a LinearLayout row/column
marginLeft/Top/Right/Bottom, paddingLeft/Top/Right/Bottom — pixel values
backgroundColor   — signed ARGB int, 16777215 is a safe default (near-white)
borderColor       — signed ARGB int, -16740915 is a safe default
backgroundResource — the literal string "NONE" when no drawable resource is set
                      (do NOT use "" or "@drawable/" — both are confirmed wrong; "NONE" is the exact
                       real sentinel value Sketchware Neo itself uses)
backgroundResColor — ""
```

**`text{}`** (present and fully populated even on containers with no visible text):
```
hint, hintColor, imeOption, inputType, line, singleLine, text, textColor,
textFont ("default_font"), textSize, textType
```

### Confirmed widget type codes (partial list of the most common)
```
0 = LinearLayout        3 = Button              6 = ImageView       9 = ListView
1 = RelativeLayout      4 = TextView            8 = ProgressBar    10 = Spinner
2 = HorizontalScrollView 5 = EditText          11 = CheckBox       12 = ScrollView
13 = Switch             16 = FAB (used only for the mandatory _fab widget)
36 = CardView           41 = MaterialButton     48 = RecyclerView   50 = ConstraintLayout
```
(A larger set of confirmed values, including many AndroidX/Material/third-party widgets, exists —
consult a fuller reference if an uncommon widget type is needed. When genuinely unsure of a widget's exact
numeric type, do not guess; use a plain, common substitute like `LinearLayout`/`TextView`/`Button` instead.)

### Events per widget
A widget's applicable events are registered separately, in `data/logic` (Part 7) — the `data/view` file
only describes appearance and structure, never behavior.

---

## PART 6 — App-wide settings

**`data/project_config`** (plain JSON, all values as strings):
```json
{"custom_java":"false","min_sdk":"21","target_sdk":"33","compile_sdk_version":"33",
 "enable_bridgeless_themes":"false","enable_viewbinding":"false","app_class":"",
 "disable_old_methods":"false","xml_command":"false","force_androidx":"true",
 "custom_gradle":"false","custom_manifest":"false"}
```

**`data/build_config`** (plain JSON):
```json
{"dexer":"D8","classpath":"","enable_logcat":"true","no_http_legacy":"false",
 "android_jar":"","no_warn":"true","java_ver":"17"}
```

**`data/permission`** (plain JSON array of Android permission strings, e.g. `["android.permission.INTERNET"]`,
or `[]` if none needed).

**`data/library`** (encrypted) — declares built-in library integrations (Firebase, AdMob, Google Maps,
etc.). If none are used, still include all four known sections, each marked disabled:
```
@firebaseDB
{"adUnits":[],"appId":"","configurations":{},"data":"","libType":0,"reserved1":"","reserved2":"","reserved3":"","testDevices":[],"useYn":"N"}
@compat
{"adUnits":[],"appId":"","configurations":{},"data":"","libType":1,"reserved1":"","reserved2":"","reserved3":"","testDevices":[],"useYn":"N"}
@admob
{"adUnits":[],"appId":"","configurations":{},"data":"","libType":2,"reserved1":"","reserved2":"","reserved3":"","testDevices":[],"useYn":"N"}
@googleMap
{"adUnits":[],"appId":"","configurations":{},"data":"","libType":3,"reserved1":"","reserved2":"","reserved3":"","testDevices":[],"useYn":"N"}
```

**`data/resource`** (encrypted) — declares bundled custom images/sounds/fonts:
```
@images
{"resFullName":"photo.png","resName":"photo","resType":1}
@sounds
@fonts
```
The actual file goes at `resources/images/photo.png` in the archive, referenced from a widget's
`image.resName` field (without the file extension).

---

## PART 7 — Logic (the visual block system)

This is the part that actually makes an app *do* things — button clicks, variables, calculations,
navigation between screens. It lives in `data/logic` (encrypted).

### ⚠ THE #1 FORMATTING RULE
Every section that holds a list of items (declared components, declared events, or a block sequence) is
written as **one JSON object per line, with absolutely no `[ ... ]` array wrapper around them.** Only
variable and list declarations (see below) are plain text lines instead of JSON.

### Sections that exist per screen
```
@<ClassName>.java_var                      — variable declarations (plain text, omit if none)
@<ClassName>.java_list                     — list declarations (plain text, omit if none)
@<ClassName>.java_func                     — function declarations (plain text, omit if none)
@<ClassName>.java_components               — declared non-visual components (always present, can be empty)
@<ClassName>.java_events                   — declared events (always present, can be empty)
@<ClassName>.java_Import_Import            — extra Java imports (rarely needed, can be empty)
@<ClassName>.java_onCreate_initializeLogic — special protected section, always present
@<ClassName>.java_onBackPressed_onBackPressed — hardware back-button handler (optional but common)
@<ClassName>.java_<widgetId>_<eventName>   — one section per actually-wired-up event
@<ClassName>.java_<funcName>_moreBlock     — one section per function body
```

### Variables
```
@MainActivity.java_var
1:score
2:playerName
0:isGameOver
```
Format: `"<typeCode>:<name>"`. Type codes: `0` = Boolean (true/false), `1` = Number (works for both
whole numbers and decimals), `2` = String (text).

### Declaring events (which button does what)
```
@MainActivity.java_events
{"eventName":"onClick","eventType":1,"targetId":"myButton","targetType":3}
```
- `eventType: 1` = a normal widget event (click, text-change, etc.); `targetType` must match the widget's
  own numeric type code (Part 5's table) — e.g. `3` for a Button.
- `eventType: 3` = a screen-level lifecycle event (`initializeLogic`, `onBackPressed`, `onResume`, etc.);
  `targetType: 0` for these.
- You can register **either** a full catalog of every possible event a widget supports (useful when
  testing/validating the generator itself) **or** just the ones actually wired to real logic (better for
  a clean, real app) — both are valid; pick based on what's needed.

### Declaring non-visual components
Anything that isn't a visible widget but the app needs to *do something* — sending the user to another
screen, or saving/loading data — requires declaring a "component":
```
@MainActivity.java_components
{"componentId":"intent","param1":"","param2":"","param3":"","type":1}
{"componentId":"myStorage","param1":"","param2":"","param3":"","type":2}
```
- `type: 1` = an Intent (needed for navigating between screens)
- `type: 2` = SharedPreferences (needed for saving/loading small pieces of data that should persist,
  including sharing data between different screens of the same app)

### The actual logic blocks

Each block is a JSON object with these fields:
```json
{"id":"10","nextBlock":11,"opCode":"setVarInt","parameters":["score","0"],
 "spec":"set %m.varInt to %d","subStack1":-1,"subStack2":-1,"type":" ","typeName":""}
```
- `id` — a text number, unique **within this one section** (ids can restart at "10" for every section)
- `nextBlock` — the id of the next statement to run after this one, or `-1` if nothing follows
- `subStack1` / `subStack2` — for blocks with a body (like "if"), the id of the first statement *inside*
  that body, or `-1`
- `parameters` — either literal values, or the string `"@<id>"` meaning "use the value computed by that
  other block" (this is how you nest expressions, e.g. `"1 + 2 * 3"`)

### ⚠ THE #1 CORRECTNESS RULE — how Sketchware Neo finds where a section "starts"
**The block holding the numerically lowest `id` in a section is treated as that section's starting
point.** This is not stated anywhere obvious — it was discovered by trial and error. The practical
consequence: **build the outer/main statement first and give it the lowest id, THEN build whatever
value-expressions it needs inside it.** If you build a condition or calculation's pieces first (giving them
low ids) and only afterward create the actual `if`/assignment statement that uses them (giving it a
higher id), Sketchware Neo will incorrectly treat one of those inner pieces as if it were the *entire*
content of that section — producing an app that does nothing (or crashes on save/build).

**Before finishing any section, always double-check that its lowest-id block is a real action (like
"set a variable", "if", "start an activity") — never a small piece like "read a variable" or "add two
numbers" — that inner piece should always end up with a *higher* number than the real action that uses it.**

### Common building blocks (confirmed, safe to use)

| What it does | opCode | Shape |
|---|---|---|
| Set a Number variable | `setVarInt` | `params:[name, value]` |
| Set a String variable | `setVarString` | `params:[name, value]` |
| Set a Boolean variable | `setVarBoolean` | `params:[name, "true"/"false"]` |
| Read a variable | `getVar` | `params:[]`, the variable's name is written in the `spec` field itself |
| Add / Subtract / Multiply / Divide two numbers | `+` `-` `*` `/` | `params:[a, b]` — the opCode is literally the math symbol |
| Check if two numbers are equal | `=` | `params:[a, b]` |
| Turn text into a number | `toNumber` | `params:[text]` |
| Turn a number into text (keeps decimals) | `toStringWithDecimal` | `params:[number]` |
| Run some steps only if something is true | `if` | body in `subStack1` |
| Run one set of steps or another | `ifElse` | true-body in `subStack1`, false-body in `subStack2` |
| Check if text is empty | `isEmpty` | `params:[text]` |
| Remove extra spaces from text | `trim` | `params:[text]` |
| Read a text box's current content | `getText` | `params:["<widgetId>"]` |
| Change a text box or label's content | `setText` | `params:["<widgetId>", newText]` |
| Join two pieces of text together | `stringJoin` | `params:[a, b]` — only 2 at a time; chain for more |
| Check if two pieces of text are the same | `stringEquals` | `params:[a, b]` |
| Save a value that should persist / be shared between screens | `fileSetData` | `params:[componentId, "key", value]` |
| Load a previously-saved value (always comes back as text) | `fileGetData` | `params:[componentId, "key"]` |
| Check whether something was ever saved | `fileContainsData` | `params:[componentId, "key"]` |
| Delete a saved value | `fileRemoveData` | `params:[componentId, "key"]` |
| Go to another screen | `intentSetScreen` then `startActivity` | see navigation pattern below |
| Close the current screen | `finishActivity` | no params |
| Close the whole app | `finishAffinity` | no params |
| Call a function you defined | `definedFunc` | `spec` = the function's full declaration text, `params` = the values you're passing it |

### Navigating between screens (confirmed pattern)
1. Declare an Intent component (see above).
2. Two blocks: `intentSetScreen` with `params:["intent", "TargetScreenClassName"]` (using the Java class
   name, e.g. `"SecondActivity"`, not the lowercase file name), then `startActivity` with
   `params:["intent"]`.
3. If this is meant to feel like "going back" (e.g. a Back button), also add `finishActivity` right after,
   so the current screen closes once the other one opens.

### Defining a function
```
@MainActivity.java_func
addTax:addTax %d.amount
```
Format: `"name:name %<type>.<paramName> ..."`. Type letters: `%d` = Number, `%s` = Text, `%b` = True/False.
Inside the function's own body section (`@MainActivity.java_addTax_moreBlock`), read a parameter with
`getArg` (works exactly like `getVar`, but for the function's own inputs).

**Important limitation: functions cannot directly "return" a value.** If a function needs to produce a
result, have it save that result into a normal variable, and have whoever called the function read that
variable afterward.

### Things that do NOT have a confirmed way to do them (as of this reference)
- Greater-than / less-than / greater-or-equal / less-or-equal / not-equal comparisons (only "equal to" is
  confirmed)
- Removing just the last character of some text (no safe way to shorten text was found)
- Storing/reading a growing list of multiple items (a list/collection system exists but wasn't fully
  mapped — avoid relying on it)
- Passing data directly from one screen to another when it opens (use the "save/load a value" mechanism
  from Part 7 instead — it works reliably across screens)
- "AND" / "OR" between two true/false conditions — instead, nest one check inside another

If a requested app feature needs one of these, say so plainly rather than faking it with a workaround that
looks right but was never confirmed.

---

## PART 8 — Assembling the final file

1. Write every file described above with its exact real content.
2. Encrypt the 6 files listed in Part 1 using the exact AES method described.
3. Place every file at its correct path inside a ZIP archive (using `project` as a root-level file, and
   everything else under `data/`, `resources/`, `local_libs/` as applicable).
4. Save the ZIP with a `.swb` extension.
5. **Before delivering it**, decrypt every encrypted file back out of the finished ZIP and check:
   - Every file is valid JSON where it should be.
   - Every screen mentioned in `data/file` has a matching section in `data/view` and `data/logic`.
   - Every widget id referenced by an event actually exists in that screen's layout.
   - Every logic section's lowest-id block is a real action, not a small internal value-piece (Part 7).
   - Every block's `nextBlock`/`subStack1`/`subStack2`/`"@id"` reference points to a block that actually
     exists in that same section.
6. Remember: passing all of the above checks proves the file is *structurally* sound — it does not prove
   Sketchware Neo will accept it or that the finished app will run correctly. Real testing (restoring the
   file in the actual app and building it) is the only real proof.

---

## Quick-reference example: a single button that shows a message

```
data/file:
@activity
{"fileName":"main","fileType":0,"keyboardSetting":0,"options":0,"orientation":0,"theme":-1}
@customview

data/view:
@main.xml
{root LinearLayout, id "linearlayout1", parent "root"}
{a Button, id "myButton", parent "linearlayout1", text "Click me"}
{a TextView, id "messageText", parent "linearlayout1", text ""}
@main.xml_fab
{the standard disconnected FAB}

data/logic:
@MainActivity.java_components
@MainActivity.java_events
{"eventName":"onClick","eventType":1,"targetId":"myButton","targetType":3}
@MainActivity.java_onCreate_initializeLogic
{a block that sets messageText to "" at startup}
@MainActivity.java_myButton_onClick
{a setText block: change "messageText" to say "Hello!" — this block MUST have the lowest id in this section}
```

This tiny example demonstrates every core mechanic: screen registration, a widget tree, a declared event,
and a correctly-ordered block section.
