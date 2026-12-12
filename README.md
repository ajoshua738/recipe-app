# Recipe Explorer

A playful Android recipe browser on the [DummyJSON recipes API](https://dummyjson.com/docs/recipes), built for the Star Media Group Senior Mobile Developer practical test.

Kotlin · XML views · MVVM · Coroutines + Flow · Room · Retrofit · Glide · Hilt

| Browse | Search | Filter | Details | Bookmarks | Dark |
|---|---|---|---|---|---|
| ![List](docs/screenshots/list.png) | ![Search](docs/screenshots/search.png) | ![Filters](docs/screenshots/filter-sheet.png) | ![Details](docs/screenshots/details.png) | ![Bookmarks](docs/screenshots/bookmarks-swipe.png) | ![Dark](docs/screenshots/dark.png) |

| Ready to cook | Gathering | Steps locked | Cooking | Bon appétit! | Completed |
|---|---|---|---|---|---|
| ![Ready](docs/screenshots/cook-ready.png) | ![Ingredients](docs/screenshots/cook-ingredients.png) | ![Steps locked](docs/screenshots/cook-steps-locked.png) | ![Steps](docs/screenshots/cook-steps.png) | ![Done](docs/screenshots/cook-done.png) | ![Completed](docs/screenshots/completed.png) |

---

## Run it

**Requirements:** Android Studio with AGP 9.5 support, and an emulator or device on Android 8.0 (API 26) or newer. Gradle runs its daemon on JDK 25 and downloads it if it's missing (`gradle/gradle-daemon-jvm.properties`).

```bash
git clone https://github.com/ajoshua738/recipe-app.git
cd recipe-app
./gradlew installDebug              # build and install on the running emulator
```

Or open the folder in Android Studio and press Run. No API key or setup is needed: the API is public.

| Command | What it does |
|---|---|
| `./gradlew testDebugUnitTest` | 112 unit tests (JVM, a few seconds) |
| `./gradlew connectedDebugAndroidTest` | 9 Espresso UI tests on a running emulator |
| `./gradlew lintDebug` | Android lint |
| `./gradlew assembleRelease` | R8-minified release APK (debug-signed so it installs anywhere, about 2.7 MB) |

CI runs all of these on every push: [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

---

## The brief, and where each part lives

| Brief | How it's done |
|---|---|
| **Recipe list**, 10 per page with `limit`/`skip`, infinite scroll | Pages load 3 cards before the end. A footer shows loading, a failed page with Retry, or "You've seen all 50 recipes!". |
| **Details screen** | Collapsing photo, pills, rating, four stat tiles, and **Ingredients / Steps tabs** you can swipe between. Bookmarked recipes add **cook mode** (below). |
| **Search** with the API's `q` | Waits 300 ms after typing; a newer query cancels the older request. Results page like the feed. Offline, it searches saved recipes instead and says so. |
| **Filters** (difficulty, meal type) over what's loaded | Quick chips plus a sheet. Options and counts come from the data. A dashed card makes the "only loaded recipes" rule visible and offers *Load 10 more*. |
| **Bookmarks**, persisted | Room. Newest first, count badge on the tab, swipe to remove with Undo that restores the old position. Its own search and the same filters, on the device. |
| *Bonus:* pull-to-refresh + error handling | Seven error kinds, each with its own words. A failed refresh over cached data is a snackbar; with nothing cached, it's a full-screen message with Try again. |
| *Bonus:* offline cache | The UI only ever reads Room, so the whole app works offline: list, details, bookmarks and search over saved recipes. |
| *Bonus:* image cache | Glide, sized to each view, with memory and a 100 MB disk cache. The CDN sends `no-store`, so this is the only image cache there is. |
| Kotlin, MVVM | One activity, fragments with ViewBinding, `@HiltViewModel`s exposing `StateFlow<UiState>`. |
| README | This file. |

### Beyond the brief

- **Cook mode.** Ingredients and Steps are plain lists until you bookmark a recipe; then *Start cooking* turns them into checklists. A pinned strip shows "8 of 12 done". The steps stay locked until every ingredient is ticked, then tick in order: the next one is raised and marked *Up next*. Ticks are saved in Room, so you can leave and come back. The last tick brings up "Bon appétit!" and files the recipe under **Completed**. Removing the bookmark mid-cook asks first.
- **A Completed tab.** Every recipe cooked to the end, latest first, with "Done 2×". *Cook again* works from here even if the bookmark is gone. Bookmark cards show "Cooking 3/15" while a cook is under way.
- **Search and filters on Bookmarks and Completed.** Same tools as Recipes, but over what's stored, so they work offline. "1 of 3 matches “pizza”"; with no match, *Search all recipes* carries the words over to the Recipes tab.
- **A designed look: "sunny kitchen".** Cream paper, ink outlines, hard sticker shadows that press in when tapped, Fredoka and Nunito, and Eggy the chef-egg mascot in four moods (happy, sad, searching, sleepy). Real photos sit on hand-tilted sticker frames; a matching cartoon food sticker shows while a photo loads or if it fails.
- **Light, dark and system themes**, from a round button in the header. The choice survives restarts.
- **Every server-backed view has loading, empty and error states.** See [States](#loading-empty-and-error-states).
- **It recovers by itself.** Lose the connection and a banner says what's showing and from when. When the connection returns, the feed refreshes without a tap, even from the full-screen error.
- **Accessibility:** 48 dp targets, TalkBack labels (cards read as one sentence), checkboxes announced as checkboxes, live regions for result counts, text that scales (checked at 150%), and "Remove animations" respected.
- **An adaptive app icon** with a themed (monochrome) layer.

---

## Architecture

```
Fragment (XML + ViewBinding)    renders one UiState; forwards taps
   ▲ StateFlow<UiState>            │ intents
ViewModel                       combines flows; screen logic in pure reducer functions
   ▲ Flow                          │ suspend calls → AppResult
RecipeRepository (interface)    the one place that talks to network and database
   ├── RecipeApi (Retrofit)         dummyjson.com, through safeApiCall
   └── Room (DAO)                   the single source of truth the UI observes
```

### Key decisions

- **Room is the single source of truth.** The network only writes into Room; screens only observe Room. One mechanism gives the offline mode, instant details, bookmarks that survive a refresh, and search results that open offline later.
- **The data model separates "what a recipe is" from "where it appears".** `recipes` stores each recipe once. `feed` holds browse order and is rewritten on refresh. `bookmarks` holds `(recipeId, savedAt)`. `feed_meta` holds the total and the refresh time. `cook_progress` holds the ticks of a cook under way, and `completions` how many times a recipe was finished and when. A refresh replaces the feed without touching the rest. Recipes in none of those tables are pruned after a day. Schema v2 added the cook tables with a tested migration, so an upgrade keeps your bookmarks.
- **Cook rules are a pure function too.** `cookState(recipe, progress, completion)` gives Locked, Ready or Cooking; Cooking knows what's unlocked, what's next and when it's complete. Ticks are written one at a time under a `Mutex`, each read fresh from Room, so fast taps are never lost.
- **State is worked out by pure functions.** `reduceFeed`, `reduceSearch`, `applyFilters` and `LocalListState` turn the cache plus request states into one `RecipesUiState`. They're plain Kotlin, so most UI logic is tested without Android.
- **Errors are values.** Every call goes through `safeApiCall` → `AppResult.Success | Failure(AppError)`. `AppError` is one of NoInternet, Timeout, NotFound, RateLimited, BadData, Server(code) or Unknown, and each has its own title, body and short form in `strings.xml`.
- **Paging is guarded.** A `Mutex` in the repository means two scroll events never fetch the same page twice. Paging stops at the server's `total`, and a failed page waits for Retry instead of retrying on every scroll.
- **One-off events** (snackbars) go through a `Channel`; state goes through `StateFlow`. Collection is `repeatOnLifecycle(STARTED)`.
- **What survives process death:** the search queries and filters of all three tabs live in `SavedStateHandle`; cook ticks live in Room; the recipe id comes in through Safe Args.
- **One filter sheet, three screens.** `FilterSheet` asks its parent screen (`FilterHost`) for the recipes, the current filters and its wording, and the chip row (`FilterRow`) is shared too.
- **Navigation:** the Navigation component with one graph; see [Navigation](#navigation) below.
- **One module, packages by feature.** At this size, Gradle modules or a use-case layer would be ceremony; the packages are laid out so they could be split later.

```
core/model      Recipe, AppError, AppResult (pure Kotlin)
core/network    RecipeApi, DTOs, mapper, safeApiCall, ConnectivityObserver
core/database   entities, DAO, converters, AppDatabase
core/prefs      ThemePreference
core/ui         shared adapters, image loading, formatting, snackbars, sticker dialog, theme menu, TabHost
data            RecipeRepository + OfflineFirstRecipeRepository, query rules
feature/recipes list, search, filters (fragment, ViewModel, reducers, filter sheet, saved-list search)
feature/detail  details screen, tab pages, cook rules, Bon appétit dialog
feature/bookmarks
feature/completed
```

### Navigation

One activity (`MainActivity`) hosts a `NavHostFragment`. The graph, [`res/navigation/nav_graph.xml`](app/src/main/res/navigation/nav_graph.xml), has a nested graph per bottom tab, each a list plus the shared details screen:

```
nav_graph (start: recipes_graph)
├── recipes_graph     RecipesFragment    ──toDetail──▶ DetailFragment (recipeId: Int)
├── bookmarks_graph   BookmarksFragment  ──toDetail──▶ DetailFragment (recipeId: Int)
└── completed_graph   CompletedFragment  ──toDetail──▶ DetailFragment (recipeId: Int)
```

- **Safe Args** generates the `toDetail` directions, so `recipeId` is type-checked where it's passed. `DetailViewModel` reads it from `SavedStateHandle`, which is how it survives process death.
- **The bottom bar's item ids are the nested graphs' ids** (`recipes_graph`, …). `setupWithNavController` keeps the selected tab in step with the screen, and a custom listener decides what a tap does. A tab always opens on its list: the recipe page hides the bar, so bringing back a recipe left open in another tab would be a dead end. The Recipes list (the graph's start) stays underneath every tab, so its search, filters and scroll survive a trip to Bookmarks or Completed.
- **The bar shows only on the three lists**, via an `OnDestinationChangedListener`.
- **Cross-tab jumps** ("View" on the saved snackbar, "See Completed recipes", "Search all recipes") go through a small `TabHost` interface the activity implements, so screens never touch the bar or the controller of another tab.
- **Transitions** are the `screen_enter` / `screen_exit` animators on each `toDetail` action. With "Remove animations" on, the system turns them off.

The full plan, including the design system and each step, is in [`docs/PLAN.md`](docs/PLAN.md).

---

## Loading, empty and error states

| Situation | What you see |
|---|---|
| First launch | A pulsing skeleton (still when animations are off), then the cards. |
| First launch, offline | Sad Eggy: "No connection … none are saved on this phone yet" with Try again. Refreshes by itself when the connection returns. |
| Offline with saved recipes | The cards, plus a sky banner: "You're offline. Showing recipes saved at 5:55 PM." |
| Pull-to-refresh fails | The cards stay; a snackbar says so, with Retry. |
| Next page fails | A footer with the reason ("That took too long. Try again.") and Retry. |
| Search, no matches | Searching Eggy: "No recipes match 'lasagne'" with Clear search. |
| Search while offline | Results from saved recipes, labelled "2 saved matches", plus a snackbar. |
| Filters match nothing loaded | Live preview in the sheet ("No matches in loaded recipes", button disabled). In the list: "0 matches in 20 loaded" and Load 10 more. |
| No bookmarks | Sleepy Eggy with Browse recipes. |
| Nothing completed yet | Sleepy Eggy explains how, with Go to bookmarks. |
| Bookmarks or Completed, no match | Searching Eggy: "No bookmarks match", with Clear search and Search all recipes. The tools hide while a list is empty. |
| Details, not bookmarked | Plain lists, and a card: "Bookmark to start cooking". |
| Steps before the ingredients are in | A dashed lock card: "3 ingredients left to tick", with Go to ingredients. Steps dimmed. |
| Removing the bookmark mid-cook | "Stop cooking this?" with Keep cooking / Remove and stop. |
| Recipe no longer stored | "This recipe wandered off" with Back to recipes. |

| ![Loading](docs/screenshots/loading.png) | ![Offline](docs/screenshots/offline.png) | ![Error](docs/screenshots/error-offline.png) | ![Filtered](docs/screenshots/filtered.png) | ![Bookmarks search](docs/screenshots/bookmarks-search.png) | ![Theme menu](docs/screenshots/theme-menu.png) |
|---|---|---|---|---|---|

---

## Edge cases handled

**API data**
- Every DTO field is nullable. A recipe without an id is dropped; a missing name becomes "Untitled recipe". Numbers are clamped, and only HTTPS image URLs are used.
- "Snack" and "Snacks" both appear in the data and are merged.
- Ingredients have no quantities in this API, so the checklist shows them as given.

**Paging**
- `skip` past the end returns an empty page, not an error, so paging stops on the server's `total`.
- A refresh while a page is loading can't interleave with it: both take the same `Mutex`.
- With filters on, scrolling doesn't page on its own (the filter is over loaded recipes). Paging is the explicit *Load 10 more*.
- A jump to the end (TalkBack scroll actions, keyboard End) scrolls by 0 pixels; that still triggers paging.

**Search**
- Queries are trimmed, inner spaces collapsed and capped at 60 characters.
- A blank query never reaches the API: it would return everything. It just shows the feed.
- A slow old query can't overwrite a newer one: `collectLatest` cancels it.
- Clearing the search restores the feed at the scroll position you left.

**Bookmarks**
- Bookmarks pin their recipe against pruning, so they open offline forever.
- Undo restores the original `savedAt`, so the bookmark returns to its old place, not the top.

**Cook mode**
- Steps go in order: only the next one ticks, and tapping a later one says "Finish step 2 first". Unticking a step unticks every step after it.
- A completed recipe can be cooked again without a bookmark; removing a bookmark never removes it from Completed.
- A fresh bookmark starts clean, but Undo after removing one brings its ticks back.
- A recipe with nothing to tick hides Start cooking and says why.
- Starting collapses the photo just before the next frame, after the cooking layout is drawn, so the bar's height is right and the toolbar pins. With "Remove animations" on it collapses without animation (an animated collapse is ignored there).
- A tick redraws its rows in place, so a quick second tap still lands.

**Saved-list search**
- Case, accents ("creme brulee" finds Crème Brûlée) and extra spaces don't matter; every word must match the name, cuisine or a tag.
- The quick chips come from the whole list, so the row doesn't jump while typing; the sheet's counts come from what the search left.

**Lifecycle**
- Rotation, dark-mode switches and process death keep the queries, filters, ticks and tab. The dialogs are DialogFragments, so they survive rotation too.
- Room re-queries the feed and its metadata separately. For a moment after a refresh the app can know "50 recipes" with no rows yet; that shows the skeleton, not "empty".

---

## Security, performance, accessibility

**Security**
- HTTPS only: `networkSecurityConfig` disables cleartext.
- HTTP logging exists only in debug builds; the release build has no logging interceptor at all.
- R8 minification and resource shrinking on release.
- Backups and device transfer exclude the database.
- Only the launcher activity is exported.
- There are no secrets: the API is public and unauthenticated.

**Performance**
- One shared OkHttp client: 15 s timeouts and a 10 MB HTTP cache (the API sends ETags).
- Glide downsamples the 1000 px source images to the view size and caches them.
- `ListAdapter` + DiffUtil + stable ids. A bookmark toggle rebinds only the button (a DiffUtil payload), not the card.
- Room runs off the main thread, and screens stop collecting 5 s after leaving the foreground.
- The release APK is about 2.7 MB.

**Accessibility**
- 48 dp touch targets.
- Cards are read as one sentence: "Classic Margherita Pizza, Italian, 35 minutes, rated 4.6 out of 5 from 98 reviews, Easy".
- Ingredient rows are announced as checkboxes with their state. Steps read as "Step 3. …".
- Live regions announce result counts and paging errors.
- Headings are marked for TalkBack navigation.
- Text scales with the system size; cards grow instead of clipping.
- Animations and image cross-fades turn off with the system "Remove animations" setting.

---

## Testing

**112 unit tests** (`app/src/test`) run on the JVM in seconds:

| Layer | Tool | What it proves |
|---|---|---|
| API + `safeApiCall` | MockWebServer | 200, 404, 429, 500, timeouts, malformed JSON and missing fields map to the right `AppError` or safe defaults |
| Mapper | JUnit | dropped ids, fallbacks, HTTPS-only images, Snack/Snacks merge |
| Room DAO | Robolectric, in-memory DB | feed rewrite keeps bookmarks, recent search results survive pruning, newest-first bookmarks, offline search by name, completing a cook counts and clears its ticks, cooked recipes survive pruning |
| Repository | fake API + coroutines-test | paging stops at total, concurrent loads fetch once, failed refresh keeps the cache, Undo order |
| Reducers + filters | JUnit | every screen and footer state, ANY-match meal types, counts |
| Cook rules + local lists | JUnit | locked/ready/cooking, steps locked until every ingredient, steps in order, out-of-range ticks, accent-free multi-word search, filters on top of search, saved state |
| ViewModels | Turbine | debounce, cancellation, offline search, retry, process-death restore, bookmark events, a full cook to Completed, fast taps kept, stop-cooking confirm |

**9 Espresso UI tests** (`app/src/androidTest`) run the real app over a fake repository injected with Hilt's `@BindValue`. They need no network and give the same answers every run. They cover opening a recipe and swiping to Steps, search and its no-results state, bookmarking into the Bookmarks tab, filtering, scrolling through every page, recovering from an offline first launch, a whole cook from bookmark to "Bon appétit!" to the Completed tab, searching Bookmarks then handing a no-match to Recipes, and switching tabs after "View" landing on the list rather than a recipe left open.

The fakes live in `src/sharedTest`, used by both sets.

**CI** (GitHub Actions) builds, runs the unit tests and lint, builds the release APK (kept as an artifact), and runs the UI tests on an API 35 emulator.

---

## Libraries, and why

The brief says no third-party libraries are *required*. I read that as "not needed", not "forbidden", and used standard ones where writing my own would be worse:

| Library | Why |
|---|---|
| **Retrofit + OkHttp** | Typed endpoints, timeouts, an HTTP cache; hand-rolled `HttpURLConnection` code would be longer and less safe. |
| **kotlinx.serialization** | Kotlin-first JSON with defaults and nullable handling, no reflection. |
| **Glide** | Downsampling, memory and disk caching, and lifecycle-aware requests, which the "image cache" bonus asks for. |
| **Room** | The offline cache and bookmarks, with compile-time-checked SQL and Flow queries. |
| **Hilt** | Constructor injection, and swapping the repository for a fake in UI tests. |
| **Coroutines + Flow, Lifecycle, Navigation (Safe Args), ViewPager2, Material Components** | Jetpack and Material standards. |
| Tests: **JUnit, Turbine, MockWebServer, Robolectric, Espresso** | |

**Fonts:** Fredoka and Nunito, both under the SIL Open Font License ([`docs/licenses`](docs/licenses)). **Illustrations:** Eggy and the food stickers are vector drawables made for this project.

---

## Assumptions

- Filters apply only to recipes already loaded, as the brief says. The app makes that visible ("4 matches in 20 loaded") rather than silently fetching everything.
- Bookmarks are per device; there are no accounts.
- Cooking needs a bookmark (or a past completion): it keeps the Bookmarks tab as "what I mean to cook", and gives ticks a reason to be stored.
- "Done" means every ingredient and every step ticked.
- Only the brief's two endpoints are used (`/recipes?limit&skip` and `/recipes/search?q`). Details come from the cache, so `/recipes/{id}` isn't needed.
- The release build is signed with the debug key so reviewers can install it directly; a real release would use a private upload key.

---

## How I used AI

I built this with **Claude Code** as a pair programmer, to show how I work with AI on a real deliverable.

**How the work was split**
- **I set the direction and made the calls.** I chose the stack (Kotlin + XML, MVVM, Retrofit, coroutines/Flow, Glide, Room, Hilt and kotlinx.serialization; no LeakCanary). I set the rules: ConstraintLayout or LinearLayout only for our own layouts, short comments, and commits with a title and a description. I rejected the first red Material mockups and asked for something playful and cartoonish, which became the "sunny kitchen" look. I decided on a theme button instead of a Settings page, Ingredients and Steps as swipeable tabs, dropping the share button, and using only the two endpoints in the brief. Later I added cook mode (with its rules: done means everything ticked, steps unlock after the ingredients), the Completed tab and its name, the "Bon appétit!" headline, and search on the saved lists.
- **Claude drafted.** It wrote the plan ([`docs/PLAN.md`](docs/PLAN.md)), the UI mockups, then the code, tests and this README, one plan step at a time.
- **Each step was verified before it was committed.** A step had to build, pass the unit tests and run on an emulator, with screenshots in light and dark mode, offline (airplane mode), at large text sizes and through the UI flows. Early steps waited for my review. Later I had it carry each remaining step through the same checks, committing as it went.

**Guardrails**
- The plan and a repo-level [`CLAUDE.md`](CLAUDE.md) hold the rules, so every step follows the same architecture and layout rules.
- Tests at every layer, written alongside the code, plus lint and CI.
- The git identity is set per repository, so these commits are authored by my personal account without changing the machine's global config.

**What the checks caught.** The point of the guardrails is that they found real bugs, not just style:
- A failed search showed the loading skeleton forever (reducer order). Found by a ViewModel test.
- Jumping to the end of the list didn't page. Found by an Espresso test; this is the TalkBack and keyboard case above.
- A fresh install flashed "No recipes yet" before the first page. Found while capturing README screenshots; the fix and its test are under [Edge cases](#edge-cases-handled).
- Adding a second button to the shared empty-state helper silently rewired every existing "Clear search" and "Browse recipes" to the hidden button (a Kotlin trailing lambda binds to the *last* parameter). Found by an existing Espresso test.
- A quick second tick could be lost while the list redrew. Found by the new cook-flow Espresso test, and fixed in the app, not the test.
- With "Remove animations" on, Start cooking left the photo open, so the list jumped on the first tick. Found by the same test (it runs with animations off) failing now and then.
- In my own review on the emulator: steps could be ticked out of order, and labels sat up to 4dp off-centre on the sticker buttons, chips and cards (their hard shadow is part of the view, and some paddings ignored it). Fixed by measuring every control's text and icon against its visible face, screen by screen, until all were within 0.6dp.
- Glide's cross-fade squashed wide hero photos, tab titles vanished after a theme change, the swipe-to-remove label disappeared in dark mode, and the Undo snackbar was too short to reach. All found on the emulator.

Every commit in the history carries a `Co-Authored-By` line, and each description says what changed and why.
