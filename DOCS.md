# Tasker Island Integration reference

[Quick start](README.md#quick-start-show-your-battery-level) · [Tasker blocks and filters](#tasker-plugin)

## Send and receive

**Breaking change in 1.4.1.** Replace `pl.nes0x.taskerislandintergration.SEND` and `pl.nes0x.taskerislandintergration.TAPPED` with the corrected actions below. The old names no longer work. Change only **Action** in Send Intent and Intent Received. Keep **Package**, **Class**, extras and your token unchanged.

Use **System → Send Intent** with action `pl.nes0x.taskerislandintegration.SEND`, package
`pl.nes0x.taskerislandintergration`, class `pl.nes0x.taskerislandintergration.SendReceiver`
and target **Broadcast Receiver**. Supply individual `name:value` extras or one `json:{…}` Extra.
JSON accepts numbers, booleans and arrays and overrides individual extras. Use `true`, `1`,
`yes` or `tak` to enable flags and `false`, `0`, `no` or `nie` to disable them. These values
are case-insensitive. Omit a flag to use its default or keep its current value on a merge.
The app generates an API token on first use; examples omit it for readability. Include it as a
separate `token` extra or top-level JSON field. Plugin actions save the current token
automatically, but actions saved before token authentication must be edited and saved again.

Listen for `pl.nes0x.taskerislandintegration.TAPPED` in **Event → System → Intent Received**.
In secure mode, callback broadcasts are explicitly scoped to Tasker, but another app can still
spoof the public `TAPPED` action. Enabling **Allow commands without a token** restores the
legacy global broadcast, so any app can also read authentic callback extras including `data`.

| Variable | Meaning |
|---|---|
| `%kind` | `item`, `brief`, `attach` or `option` |
| `%key` | Entry identifier |
| `%gesture` | `tap`, `card_tap`, `long`, `expanded_tap`, `open`, `button`, `input`, `shown`, `hidden`, `timeout`, `dismiss`, `expire`, `page` or `option` |
| `%id` | Button or switch ID |
| `%value` | Button value, submitted text, page number starting at 1 or a switch state (`true` or `false`) |
| `%data` | Custom data from the entry |

## Brief cards

| Field | Behavior |
|---|---|
| `title`, `text`, `subtitle` | Title up to 32 characters, falling back to text. Subtitle up to 120 characters |
| `emoji`, `icon_b64`, `tone` | Left icon. Base64 overrides emoji. Tint with `accent`, `alert` or `none` |
| `trailing_text`, `trailing_emoji`, `trailing_icon_b64`, `trailing_tone` | Right text up to 16 characters, optional icon and tint |
| `shape` | Preferred shape in Brief: `wide` (default) or `square`. This does not resize the page opened by a tap |
| `draws_content` | Defaults to false. On a compatible host, the add-on renders the card using `exp_title`, `exp_body`, `exp_emoji`, `exp_icon_b64`, `exp_image_b64`, `exp_progress` and related colors |
| `card_tap` | Optional action that replaces opening the page on card tap. `callback` emits `%gesture=card_tap`; a handled action collapses the expanded island |
| `page` | Defaults to true. False hides the page; `card_tap` can still handle taps |
| `brief_tap` | Actions on page creation. Defaults to `default`. Alias `tap`. Use `callback` for `%kind=brief` and `%gesture=tap`, or `callback+collapse` to close Brief afterward |
| `page_header` | Defaults to true. Fills blank `exp_title` and `exp_body` with the card title and subtitle |
| `page_height` | Initial height 80–640 dp. Falls back to `exp_height`, then 240 dp with custom content or 96 dp without |
| `on_shown`, `on_hidden` | Actions on view creation and disposal. Callbacks send separate `shown` and `hidden` events |

Essentials draws the card row by default. `shape`, `draws_content` and `card_tap` require the
host's `supportsCardShapes` capability. Older hosts safely receive the original wide template
and retain the existing page-open behavior. If the add-on draws the card, it uses the host's
requested dimensions and shape. The editor preview shows the chosen shape. Essentials controls
the final layout.

To mix shapes, give each card a different key. Two cards with the same key update the same
entry, including when both omit the key and use `default`. For example, send these two actions.

```text
json:{"kind":"brief","key":"battery","title":"%BATT%","shape":"square"}
json:{"kind":"brief","key":"plan","title":"Plan","shape":"wide"}
```

If both appear with the same shape, check **Island → Brief → Sections → Edit** in Essentials.
Choosing a shape for **Tasker Island Integration** there overrides all its cards. The add-on
cannot clear that preference. The host at the pinned revision offers only wide and square in
this picker, with no option to restore individual shapes after choosing an override.

For a single card, open its page separately to verify that the page size is unchanged.
The provider draws controls after the page opens, so automatic collapse can briefly animate.
Updating content does not count as another tap. Recreating the page can repeat tap and shown
events. Existing cards using on_shown retain their default behavior.

The host normally associates collapse with a provider item. To close Brief, the integration
uses the host launch route with a windowless entry point. The app screen opens only for an
explicit `open_app` action allowed in Settings. This behavior depends on the host.

**Toggle a light and collapse**

```text
json:{"kind":"brief","key":"light","title":"Light","subtitle":"Tap to toggle","emoji":"💡","brief_tap":"callback+collapse","data":"toggle-light"}
```

**Open a page with buttons**

```text
json:{"kind":"brief","key":"tasks","title":"Tasks","exp_buttons":"Refresh=refresh;Done=done@collapse;Close=@collapse"}
```

Done sends `%gesture=button` and `%id=done` before collapsing. Close only collapses.
Set `brief_tap:callback` to receive an event when the page opens.

## Common fields

| Field | Behavior |
|---|---|
| `kind` | `item` by default, or `brief`, `attach`, `option` |
| `key` | Up to 40 characters, defaults to `default`. Reuse within a kind to update. Pill keys cannot start with `brief.` or `attach.`. Option keys cannot contain `=` |
| `data` | Included in events as `%data` |
| `merge` | True updates supplied fields only. An explicit empty JSON value can clear a field |
| `expire_s` | Seconds until removal. With merge, omit to keep the deadline or send 0 to cancel it. `on_expire` runs during processing or after restart |
| `token` | Required for exported API intents. Use the generated Settings token as a separate Intent extra or a top-level JSON field. Open mode deliberately permits requests without it |
| `action` | Blank adds or updates an entry. Otherwise selects a command |

Store up to six items, four cards, one attachment and twelve options. Newest entries come first.

In an update or a batch, `expanded:false` clears the pill panel and `page:false` clears Brief
page controls and actions, including those sent in the same update. A custom Brief card can
still display its own content. Include `draws_content:true` with `page:false` to set the
card title, description, images, progress and colors using the shared `exp_*` fields.
When merging, disabling only the page keeps the existing custom card content.
The builder checks the 64-row limit for both arrays and shorthand. Existing profiles with
longer shorthand lists still display the first 64 rows.
A hidden line skips automatic `peek` even if `line_visible:false` came from an earlier update. Allowing a line only makes it available: turn on **Show line after sending** (or run `peek`) to request it. Essentials decides whether to render the line, based on its presentation settings and whether another view is already open. The add-on can confirm it sent the request, not that it appeared on screen.

## Tasker commands

| Action | Behavior |
|---|---|
| `remove` | Delete the specified kind and key |
| `clear` | Delete all entries of the specified kind. Leave kind blank to clear everything |
| `expand` | Expand an item with a view by key. One request per 30 seconds |
| `peek` | Show the item line by key. One request per 10 seconds. `peek_ms` accepts 1000–8000 ms, defaults to 5000 and uses the Essentials setting for 0 |
| `collapse`, `dismiss` | Close the item or current Brief page by key. Attachments can send callbacks and disappear via remove |
| `keep_alive` | Postpone automatic collapse |
| `batch` | Store and publish the `entries` array together |
| `republish` | Resend saved state to Essentials |
| `open_app` | Open TaskerIslandIntegration when allowed in Settings |

A batch accepts 1–23 configurations with individual kind, key, merge, expiry and content.
An invalid kind or key rejects the entire batch. Keep the token outside the list and send
remove, open and preview requests separately.

```text
json:{"action":"batch","entries":[{"key":"status","text":"Ready","merge":true},{"kind":"brief","key":"plan","title":"Daily plan","subtitle":"2 tasks"}]}
```

## Gestures and actions

**Island gestures** controls `tap`, `long_press` and `on_open`. Tapping the pill expands an item
with a view or sends a callback without one, unless you choose another action. Tapping the line
opens the expanded view if available; the SDK does not expose a separate line tap action for providers.
The Essentials long-press assignment on the pill takes precedence over the item’s action.
Background taps (`expanded_tap`) and text submissions (`input_action`) default to callback. Buttons run their own actions.

On supported forks, `on_timeout` runs when the expanded timer ends and can send `%gesture=timeout`.
With `dismissible:true`, swiping can run `on_dismiss` and send `%gesture=dismiss`.
Without `remove` the saved entry can reappear. Essentials owns swipe handling and forwards
taps as DOWN/UP pairs. The builder ignores `swipe` and `swipe_*` on import.
Use `exp_pages` for long content because the tested host ignores `scrollable` and `sticky`.

| Action token | Behavior |
|---|---|
| `callback`, `tasker` | Send the current event |
| `ignore`, `none` | Skip the provider action. Host navigation still works |
| `default` | Use the default behavior, such as opening a Brief page |
| `expand`, `expand:key` | Expand this or another item. A standalone `expand:brief` on a pill can open the enabled Brief overview |
| `collapse`, `dismiss`, `remove`, `peek`, `keep_alive`, `clear` | As above. Remove targets this entry and clear targets all kinds |
| `open_app`, `open` | Open the app when allowed, otherwise send a callback |

Join tokens with `+` in execution order, for example `callback+collapse`. A standalone native
pill action such as expand can bypass provider request limits.

## Pills, lines and priority (`kind:item`)

| Field | Behavior |
|---|---|
| `text`, `text2`, `emoji`, `icon_b64` | Two slots, in order of icon, text, text2. Up to 32 characters per text. Empty pills show a dot |
| `compact_cells` | JSON array of 1–2 cells with unique keys. Each supports `key`, `text`, `emoji`, `icon_b64`, `tone`, `solo_only`. A cell can combine icon and text. A valid list replaces the standard layout |
| `tone`, `text_tone`, `text2_tone`, `icon_tone`, `line_tone` | Choose accent, alert or none. None preserves icon colors. Line tint affects the line icon. Essentials uses its own text colors despite SDK text tint fields |
| `solo_only`, `text2_solo_only`, `icon_solo_only` | Show the corresponding field only when alone |
| `compact_visible` | False hides the pill while keeping line and expanded view available |
| `placement`, `priority`, `priority_override` | Dynamic or pinned. Lower numbers rank higher, default 30. User ordering overrides priority. An override can temporarily take precedence |
| `line_visible`, `line_start`, `line_end`, `line_emoji`, `line_icon_b64` | False disables the entire line. When enabled, it can reuse the pill text and icon. Up to 120 characters per side |
| `peek`, `peek_ms`, `expand` | Request after sending. Expansion requires a view and takes precedence over peek. A blank line duration uses 5 seconds; 0 uses the host duration |
| `dismissible` | Allow swipe dismissal. On compatible forks `on_dismiss` can run actions such as `callback+remove` |
| `expanded` | True enables an empty view. Providing content through exp_* fields also enables it |
| `expanded_timeout_s`, `on_timeout` | View timer in seconds (1–86400). A blank time uses the host setting, and 0 disables the timer. When it ends, the host collapses the view by default or runs the configured timeout action instead |

Combine a music icon and label in the first cell and show a count in the second.

```text
json:{"key":"music","compact_cells":[{"key":"track","emoji":"🎵","text":"Music","tone":"none"},{"key":"count","text":"2/3"}]}
```

## Content and buttons for items, Brief pages and attachments

| Field | Behavior |
|---|---|
| `exp_title`, `exp_body`, `exp_image_b64` | Title, description and full-size Base64 image |
| `exp_icon_b64`, `exp_emoji` | Header icon (Base64 PNG) or emoji. A valid icon takes precedence. Selecting a Material icon does not replace the panel image. |
| `exp_progress`, `exp_progress_label` | Progress from 0 to 100 and optional caption |
| `exp_rows` | Up to 64 rows using `Label=Value;…` or an array such as `[{"label":"Wind","value":"12 km/h; gusts"}]` |
| `exp_input`, `exp_input_button`, `input_action`, `input_clear` | Hint, button label (default OK), actions and clearing behavior. False keeps the text. The button and keyboard Done both send an Island event to the Tasker plugin with the typed `%ti_value`. The `callback` action also sends a TAPPED intent with `%value` |
| `exp_pages`, `on_page` | 1–8 pages. A change sends the Tasker plugin an event with the one-based page number in `%ti_value`. With `on_page:callback`, the TAPPED intent also includes `%value` |
| `exp_buttons`, `exp_button_columns` | Up to four buttons. Defaults to two per row in Brief and up to four elsewhere |
| `exp_height` | Initial height 80–640 dp or 40–240 dp for attachments |
| `exp_bg`, `exp_text_color`, `accent` | Colors such as `#101820`. Background also accepts `transparent` or `host` to show Essentials behind the content. Text defaults to a contrasting color. Buttons use the accent with automatic contrast. Connected previews use the host accent |

The short form `Label=id@action1@action2` adds a callback automatically when an ID is present.
Use `@collapse` alone to collapse without sending the TAPPED intent. Any button still sends the native Tasker plugin event with `%ti_id` and `%ti_value`. The full form sets ID, value and actions independently.

```text
json:{"kind":"brief","key":"mode","title":"Mode","exp_buttons":[{"label":"Enable","id":"mode","value":"on","actions":"callback+collapse"},{"label":"Close","actions":"collapse"}]}
```

The builder checks action names in both button formats. A variable in an action defers
validation of that action until Tasker substitutes its value. Unknown action names or an
empty `expand:` target prevent the update.

Each page can override exp_title, exp_body, exp_emoji, exp_icon_b64, exp_image_b64, exp_progress,
exp_progress_label and exp_rows. Buttons, input and colors are shared.

```text
json:{"kind":"brief","key":"plan","title":"Daily plan","exp_pages":[{"exp_title":"Morning","exp_body":"Prepare tasks"},{"exp_title":"Afternoon","exp_body":"Check progress"}],"on_page":"callback"}
```

## Attachments and options

`kind:attach` appears below the expanded player when attachments are enabled.
Essentials compares the full track title with `match_title`, ignoring case and surrounding spaces.
The SDK receives up to 120 characters. Leave it blank for a fallback when no attachment matches the current track.
Height defaults to 72 dp. Use `beat_ms` for the glow period (250–2000 ms),
`beat_offset_ms` to shift the pulse (requires the playback position). Use `moving_lights:false` to stop the moving spots; the glow can still pulse.
A new attachment replaces the previous one.

`kind:option` creates a switch in Essentials provider settings. Title accepts 48 characters
and falls back to text or key. `checked` defaults to false. Changes persist and send an event with the key and state: `%ti_gesture`, `%ti_id` and `%ti_value` for the plugin, or `%gesture`, `%id` and `%value` in the TAPPED intent.

## Island SDK compatibility

The [original](https://github.com/sameerasw/essentials/releases/tag/v22.1-beta.3) and
[Nes0x](https://github.com/Nes0x/essentials/releases/tag/fork-v22.1-beta.3-build.22)
GitHub builds both report version code 76. The app checks package and signing certificate.
The schema alone cannot identify extensions.

| Feature | Requirement |
|---|---|
| Pills, Brief and switches | Approved connection to a host supporting those features |
| Audio attachment | The active host reports `supportsAttachments` |
| `expanded_timeout_s`, `on_timeout`, `on_dismiss` | Nes0x certificate and version code 76 or newer. Future compatibility is assumed because the SDK lacks individual capability flags |
| Brief `shape`, `draws_content`, `card_tap` | The active host reports `supportsCardShapes` |
| `dismissible`, `expire_s`, `on_expire` | Independent of the three fork extensions |

Older or unrecognized builds use the basic feature set. The builder hides the three extensions and skips them in validation when exporting
for these hosts. The draft keeps the settings for portable export.
Host publication filters them even for direct intents and batch entries. Saved Tasker profiles
remain unchanged. Approve access again after changing host signatures.

The pinned SDK revision is `f154a29d31687c3494b7b66953778461342878b4`. Manifest metadata provides the label, description,
priority and settings screen. The SDK verifies the saved host certificate. Settings shows
its fingerprint and lets you revoke access. Reconnection republishes stored entries.

The provider handles sizing, animation snapshots, accent, padding, camera clearance, input focus,
touch keep-alive and host requests. Essentials controls rate limits, swipes, pill text, user
priority and attachments. Audio attachments lack a dedicated keyboard and keep-alive scope.
The tested host does not propagate light and dark mode changes in HostInfo.

[SDK documentation](https://github.com/Nes0x/essentials/blob/f154a29d31687c3494b7b66953778461342878b4/docs/ISLAND_PROVIDERS.md) · [Host implementation](https://github.com/Nes0x/essentials/tree/f154a29d31687c3494b7b66953778461342878b4/app/src/main/java/com/sameerasw/essentials/island/remote)

## Tasker plugin

Use **Island action** to create or update a pill, Brief card, audio attachment or switch, or choose Command to control existing entries. Use **Get information** to query installation, connection, version, fork identity, active entry or active entry keys. **Custom JSON** and the four profile states remain separate.

In **Profile → Event → Plugin → TaskerIslandIntegration → Island event** choose an event type. Open **Filters** for optional exact matches by item type, item ID and button or switch ID. A blank field matches any value. Existing filters remain editable if you change the event. **Task variables → ?** lists the six outputs. The event type selector matches one event, or all forwarded events if Any event is selected. Event delivery depends on the configured actions and host support.

| Event in Tasker | Gesture value | Meaning |
| --- | --- | --- |
| Any event | - | Every forwarded event matching the filters. |
| Tap | `tap` | Forwarded tap; configure the tap action to send an event. |
| Brief card tapped | `card_tap` | Optional card-level action configured with `card_tap`; it overrides opening the page. |
| Long press | `long` | Forwarded long press; host behavior can take precedence. |
| Tap on view background | `expanded_tap` | Tap on custom content background. |
| Open request from Essentials | `open` | Delegated open action, not appearance of a view. |
| Button pressed | `button` | Button sends its ID and configured value. |
| Text submitted | `input` | Submitted text is returned as the event value. |
| Page changed | `page` | Page navigation; value is the one-based page number. |
| Switch changed | `option` | Switch state changed. |
| View appeared | `shown` | View created; may recur on recreation. |
| View disappeared | `hidden` | View disposed; not necessarily entry removal. |
| Dismissed by gesture | `dismiss` | Gesture dismissal on a compatible fork; entry may remain saved. |
| View timed out | `timeout` | Expanded timer elapsed on a compatible fork; entry may remain saved. |
| Entry expired | `expire` | Saved entry expired and was removed. |

### Updating existing profiles

**Breaking change.** The 27 blocks labelled “legacy” have been removed. Tasker cannot run or edit those blocks after the update. There is no automatic conversion.

For manual intents, [update the SEND and TAPPED actions](#send-and-receive) as soon as you install 1.4.1.

Before updating, back up Tasker. In a copy of each affected task or profile, replace the old block using the table below. Copy the original fields, variables, keys and filters. Test the replacement, then disable the old profile to avoid duplicate callbacks.

| Removed block | Replacement and selection |
| --- | --- |
| Create or update pill, Brief, attachment or switch | Island action → Pill, Brief card, Audio attachment or Switch |
| Expand, Collapse, Show line | Island action → Command → Expand, Collapse or Show line |
| Remove, Clear, Batch update | Island action → Command → Remove item, Remove all or Send batch. A blank type clears all types. |
| Is Essentials installed, Is connected, Get Essentials version | Get information → Is Essentials installed?, Connection to Essentials or Essentials version |
| Is Nes0x fork, Is item active, Get active items | Get information → Is the Nes0x version installed?, Is an item active? or List active items |
| Pill tapped, Pill long pressed | Island event → Tap or Long press. Limit Tap to **Pill** to exclude Brief. Long press already applies only to pills. |
| Button clicked, Text submitted, Page changed, Switch changed | Island event → Button pressed, Text submitted, Page changed or Switch changed |
| Item expanded, Item collapsed | Island event → View appeared or View disappeared |
| Item dismissed, Item expired, Expansion timed out | Island event → Dismissed by gesture, Entry expired or View timed out |

Island action, Get information, Custom JSON, Island event and the four states keep their component names and result variables. Existing Any island event profiles still match all gestures unless you select a filter. The published package and Essentials provider names retain the spelling `taskerislandintergration`. Install over the existing app with the same signing key to keep local data and the API token.

The localized action and event labels do not change the Send Intent JSON keys, values or callback broadcast contract. In the builder, Send event corresponds to callback; a visible view is not the same thing as a saved active entry.

## Delivery and SDK limits

Tasker still receives the existing result code for accepting a valid command. Island action and Custom JSON also return an optional localized summary in `%ti_feedback` and a machine-readable snapshot in `%ti_delivery`. Use the latter for conditions. SEND remains a one-way broadcast. No new fields are required in existing profiles.

Images that exceed 180,000 Base64 characters are skipped if they reach the add-on; the rest of the item can still be sent. Check `%ti_feedback` for the reason. The Tasker editor warns before saving without an oversized image and refuses to save if the whole configuration is still too large. For images supplied by a Tasker variable, resize or compress them **before** the plugin action: Android can reject a large result of variable substitution before the add-on receives it.

| Delivery | Meaning |
|---|---|
| `sent` | The SDK call returned. Essentials can still ignore the request. |
| `partial` | A list was sent with an attachment or extension fields omitted. |
| `offline`, `failed` | No session, or a call failed and delivery is uncertain. Check the local list before retrying. |
| `pending`, `cancelled` | A delayed request is waiting or was cancelled. The open dialog updates when the request finishes. Tasker gets only the initial snapshot. |
| `blocked`, `wrong_type`, `brief_inactive` | Check app opening permission, target type or the open Brief page. |
| `missing`, `no_view`, `no_line` | Check the pill ID, enable its expanded view or turn on its line. |

A save, removal or clear changes local entries even offline. Reconnection sends the current, unexpired list. One-off requests such as expand and peek are not replayed. A save with an automatic request reports list delivery first. The follow-up has its own status in the dialog.

At SDK revision `f154a29`, `IslandHostHandle.publish` and `request` return no execution result. `ProviderConnection` silently limits popups and reports attachment and Brief-card-shape capabilities. `HostGrantStore` verifies local approval. Neither that approval nor `HostInfo` reveals effective permissions, display filters, Brief settings, track matches or a visible item. The app can link to Island, Brief and attachment settings using Essentials deep links. Older builds may open only Essentials.

**Changes needed in Essentials and its SDK**

* Return request IDs and asynchronous results for validation, acceptance, rejection and display. Include a reason and retry delay for throttling.
* Publish changes to effective access, per-feature support, visibility restrictions and per-entry suppression, including media matching. Report reasons without exposing private media or other apps’ data.
* Provide stable settings destinations for each integration and permission. Negotiate optional capabilities so older hosts keep working without certificate-based guesses.

## Interactive builder

In **Basics**, choose a template to get started, then select a component, enter a unique key and
fill in the primary content. **More ways to start** contains the library and JSON import.
**Island action** and standalone builder let you choose the component or command. **Options** groups appearance,
interactions and lifetime. Commands go straight to **Export**. Tap any step in the step bar
to jump directly to it, or use **Back** and **Next**. Android system Back also returns to the previous applicable step (commands skip Options); on Basics, Back returns to the island or leaves the Tasker editor. Your draft is retained and export and live
testing still require valid fields. The component picker explains each type and displays an icon.
Field and choice labels are translated; the original API keys and values remain in JSON.
Enter your own symbol in **Custom**, or search the complete bundled Material Icons Round catalog in a pill, preview line, Brief card or expanded header. English icon names and aliases are searchable, along with common Polish search terms. The catalog works offline. Material icons are sent as PNGs; existing Tasker profiles and the Essentials SDK do not need to change. The preview groups the compact and expanded content without
repeating an icon-only preview line. Review details still distinguish sending a request from
confirmation that Essentials displayed it. The small preview stays above the form as you scroll. Tap the bar to expand or collapse it in place. In the expanded bar, try page navigation, text input and
buttons locally. The preview shows the page number even without an extra page change action.
**Export** shows the Tasker events and JSON. **Feedback** lists problems and tips.
In both editors, expand the preview bar to find **Check before adding**. Commands without a preview show that action directly in the top navigation. Swipe across the form, or tap a step, to move between steps.
Confirming a test can replace, evict or delete real entries. Use disposable keys for testing.
You can also open the review when you use a variable. When values are still unknown, the preview uses samples. **Send anyway** sends the original display text to Essentials without substituting values. With Essentials disconnected, **Save anyway** saves it locally. Neither happens until you confirm. Variables in targets, commands or fields that require a typed value must be resolved by running the saved task in Tasker.

Templates fill the editor, not the Tasker profile. Use **Phone battery** with Tasker's built-in
`%BATT` variable or pair **Square battery card** with **Room temperature** in Brief. Set
`%room_temp` from your own sensor first. **Next departure** expects `%bus_line` and
`%bus_minutes` from a timetable or API. Run **Laundry is done** from a washer notification
or a home automation; its Done button removes the card.

### Colors and appearance

Use **Settings → Appearance** to change the add-on's palette. The theme can follow system colors on supported Android versions or use a preset or custom color. It does not change Essentials' theme.

For fields that accept a color, such as expanded text, accent or background, choose from the palette, enter HEX or use a Tasker variable. When the task runs, the variable must resolve to a valid value for that field. For icon tint options, **Island accent** follows the current Essentials Island color. With automatic icon colors, Essentials can pick a color from the album art while music plays. **Alert color** uses the Essentials warning color. **Original icon color** leaves the bitmap or emoji alone. These options only affect the icon, not the pill or line background. They do not accept HEX. Material icons selected in the builder use the Island accent by default. Existing icons saved before this distinction keep their original behavior. Choose **Island accent** for an existing pill icon to follow Essentials without replacing the icon.

Expanded panels leave the Essentials backdrop visible by default. Buttons use a subtle tint based on the accent Essentials reports. A custom background or accent overrides those defaults. Essentials chooses pill and line text colors; the saved text-tint fields remain valid in JSON but the current host does not render them.

### Sample Tasker profiles

The **Tasker profiles** area in the template picker saves a single `.prf.xml` file.
It does not read or replace your existing profiles. Use a separate project for testing.

- **Live battery level** updates its pill on Tasker's Battery Changed event.
- **Charging indicator** shows a different pill when power is connected and removes it when power is disconnected.

Each profile uses the same content as its matching template in the editor: **Phone battery** or **Charging indicator**. Picking either template fills the editor first and offers to save the profile. Choosing **Not now** keeps only the template.

In Tasker, touch and hold **Profiles**, choose **Import**, and select the file. The tasks use
the native **Island action** plug-in, not Send Intent.
- **Save without token** creates a shareable file. After importing, open each Island action, go to Export and select **Save in Tasker** once to authorize it before enabling the profile.
- **Only for me** includes the current device token. The app writes it only to a supported local Android folder. Keep the file private and delete it once you import it. No separate authorization step is required on that device.

Neither option requires a global variable or a change to Tasker's external-access settings.
If Tasker says **no Project found**, import the `.prf.xml` from **Profiles**, not from the project bar.

**Library** stores independent local copies of the active configuration. Enter a name, then
choose **Save as new**. To revise one, open it, edit it and choose **Update**. The name field
also supplies the new name for **Rename**. Search and filter by kind, duplicate a record or
confirm deletion. **Saved island entries** reads the provider's local feed, excluding the internal
expiry timestamp. Set a new lifetime before sending. Library operations never publish.
Saving an action in Tasker takes a separate snapshot.

**Import JSON** opens the current configuration as editable text. Paste, open a UTF-8 file,
copy JSON or a Send Intent Extra, or save a document. Import applies the text. Review unknown
fields and either cancel, edit the original text or confirm skipping them. Tokens are omitted
from builder exports and the library. Send Intent supplies the token separately; plugin actions
attach the current token automatically.

* The pill has two cells. A Base64 icon takes precedence over emoji. Custom cells replace
  standard ones. The line can inherit the standard text and icon. A hidden line disables peek.
  Expansion wins over peek. Priority is clamped to 11–100, with override before user order.
* On an item, content can imply expansion. Explicitly disabling it excludes surface fields.
  A merge with explicit shutdown also removes previous surface fields. Missing patch fields
  normally retain their values. Use the text editor for explicit empty strings.
* A Brief page defaults to enabled. Disabling it removes page interactions. To keep buttons
  usable, leave the card tap override blank and avoid closing the page in `brief_tap`. Input actions require
  an input. Page actions require multiple pages except for conditional or partial updates.
* Original and unrecognized hosts omit fork timer and dismissal fields by default. Choose
  **Other versions of Essentials → Include Nes0x features** to prepare a portable configuration. Publication still checks the
  actual host. Audio tests require advertised support. A switch has no expanded view.

Use **⋮** beside a switch for explicit values, defaults and variables. Partial updates show **Keep current** for omitted flags. Use the % chip for variables in choice fields. Type variables directly into text and numeric
fields. In Tasker, put **Variable Set** before the plugin action. Enter the variable name in
**Name** and the value in **To**. Use that same name in the editor. For choices, use the
literal value shown alongside the translated label. Leave out the label and quotation marks.

| Field | Name in both editors | Example value in Tasker |
|---|---|---|
| Card shape | `%shape` | `square` or `wide` |
| Switch | `%enabled` | `true` or `false` |
| Icon tint | `%tint` | `accent`, `alert` or `none` |
| Progress | `%progress` | `75` |
| Button actions | `%actions` | `callback` |
| Information rows | `%rows` | `[{"label":"A","value":"1"}]` |

New plugin actions validate variables at execution. A variable representing a list can hold
the entire JSON array shown under the field. Existing actions retain their original bundle encoding.

```text
json:{"key":"job","text":"%BATT%","expanded":true,"exp_progress":"%progress","exp_body":"%text","expanded_timeout_s":0}
json:{"kind":"brief","key":"plan","title":"%TIME%","page":true,"exp_buttons":[{"label":"OK","id":"ok","actions":"callback+collapse"}]}
```
