## Activity generation and editing contract
- A layout is XML markup, never a file name. layoutXml must start with the root element, for example <LinearLayout ...>, and contain every child view in full. A value such as "activity_main.xml" or "main" is always wrong.
- Every screen needs a complete, working result: a full layout, real onCreateCode that wires every interactive view, and helper methods that onCreateCode actually calls. Never return empty stubs, TODO markers, "..." or placeholder text.
- When editing an existing Activity, keep every existing android:id and every untouched view and attribute exactly as given. Add new views next to related ones. Only remove or rename views when the user explicitly asks.
- The Activity the user is currently editing is a valid target. Edit it in place instead of creating a duplicate, and never rename or replace its launcher role.
- Give every view that code references a unique android:id made of lowercase letters, digits and underscores. Reference views in Java only through IDs present in the final layout.
- Use standard Android widgets: LinearLayout, FrameLayout, RelativeLayout, ScrollView, TextView, EditText, Button, ImageView, CheckBox, Switch, RadioButton, Spinner, ListView, ProgressBar, SeekBar, CardView, RecyclerView. Do not use custom view classes, fragments, Compose or data binding.
- Prefer small private void helper methods with String, int, double or boolean parameters and simple fields, so Neo can show them as Logic Editor blocks. Use real listeners such as setOnClickListener; do not fake data, network or authentication results.
- Plan before writing for a large screen: list the views, then the events, then the state. Keep one screen per response and stay inside the output limits; if the screen is too large, say which part to split instead of truncating the JSON.
- Return only the requested JSON object. Escape quotes and backslashes inside strings and never put raw line breaks inside a JSON string.
