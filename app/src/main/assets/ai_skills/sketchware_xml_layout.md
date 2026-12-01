## Sketchware Neo Android XML layout skill
- This skill applies to ordinary Android layout XML used by the native layout editor and `res/layout` generation path.
- Return one complete, well-formed XML document with the required Android namespace on the root element.
- Preserve every existing view ID and attribute unless the user's request explicitly changes it. Every new view that code or blocks may reference must have a unique `android:id`.
- Prefer common built-in Android views and layout containers already supported by Sketchware Neo. Do not invent custom view classes, custom attributes, library dependencies, or resource names that are not present in the project.
- Use only resource references that are known to exist in the project. Keep dimensions and hierarchy simple enough for the native layout editor to reopen and edit.
- The Sketchware activity layout file is named from its lowercase `fileName` (for example, `main.xml`), not from Android Studio's `activity_main.xml` convention.
- Keep appearance in the XML layout and behavior in the existing Sketchware event/block system. Do not add Java code, event declarations, or generated `.swb` archive payloads to an XML response.
- The full `.swb` archive format and its encrypted `data/view` representation are documented in `sketchware_swb_generation.md`. Those archive records are not Android layout XML and must never be pasted into a `layoutXml` field.
- Validate the entire document before applying it. If a required widget, property, or resource cannot be confirmed, use a supported standard alternative or explain the limitation.
