# Recipe Explorer — Plan

A playful Android recipe browser built on the [DummyJSON recipes API](https://dummyjson.com/docs/recipes), written as the Star Media Group Senior Mobile Developer practical test.

- **Mockups:** [Recipe Explorer — UI mockups](https://claude.ai/artifact/QNu7nZwjp8csmnV3gjA2A8). This is the visual spec; every screen and state below has a board there.
- **Brief:** list (10 per page), details, search, client-side filters, persisted bookmarks. Bonus: pull-to-refresh and error handling, offline cache, image cache. Kotlin, MVVM, no third-party libraries required.
- **Goal:** meet every requirement and exceed it on design, edge cases, loading and error states, security and performance, with each decision explained in the README.

---

## 1. Working agreement

| Rule | Detail |
|---|---|
| Step by step | Build one step → you test it → commit and push → next step. Nothing is pushed untested. |
| Layouts | Our own layouts use **ConstraintLayout or LinearLayout only**, never FrameLayout or RelativeLayout. Framework views that extend FrameLayout internally are fine (FragmentContainerView, MaterialCardView, NestedScrollView). |
| Comments | Short and only where the *why* isn't obvious. No narrating comments. |
| Commits | A title line (≤ 60 chars, imperative) and a description body saying what changed and why. |
| Git identity | Repo-local `ajoshua738`. Global git config is never touched. |

Commit example:

```
Add Room cache for recipes and bookmarks

Recipes are stored once by id; the feed table keeps browse order so a
refresh can rewrite it without touching bookmarks. Bookmarks keep only
(recipeId, savedAt) and pin their recipe row against pruning.
```

---

## 2. Tech stack (locked)

Stable versions, checked on 8 Dec 2026.

| Area | Library | Version |
|---|---|---|
| Build | AGP (built-in Kotlin), Kotlin compiler, KSP | 9.5.3, 2.4.21, 2.3.15 |
| Core UI | core-ktx, appcompat, activity-ktx, fragment-ktx | 1.19.1, 1.8.0, 1.13.0, 1.9.1 |
| | material (Material 3 components) | 1.14.0 |
| | constraintlayout, recyclerview, swiperefreshlayout | 2.2.2, 1.4.0, 1.2.0 |
| | viewpager2 (swipe between the detail tabs) | 1.1.0 |
| | core-splashscreen | 1.2.0 |
| Architecture | lifecycle (viewmodel, runtime) | 2.11.1 |
| | navigation (fragment, ui) + Safe Args | 2.10.2 |
| | Hilt | 2.61 |
| Async | kotlinx-coroutines-android | 1.11.0 |
| Data | kotlinx-serialization-json | 1.13.0 |
| | Room (runtime, ktx, compiler via KSP) | 2.8.5 |
| Network | Retrofit + kotlinx-serialization converter | 3.0.0 |
| | OkHttp + logging-interceptor (debug only) | 5.5.1 |
| Images | Glide (+ KSP for `AppGlideModule`) | 5.0.10 |
| Tests | JUnit 4, coroutines-test, Turbine | 4.13.2, 1.11.0, 1.2.1 |
| | MockWebServer, Robolectric, Room testing | 5.5.1, 4.18.1, 2.8.5 |
| | Espresso, androidx.test ext-junit, hilt-android-testing | 3.7.0, 1.3.0, 2.61 |

**Third-party** (not Google/JetBrains): Retrofit, OkHttp, Glide, plus Turbine in tests only.

**Left out on purpose:**
- **Paging 3:** 50 recipes, and client-side filtering is simpler over a plain list.
- **Shimmer:** the skeleton is our own and respects reduced motion.
- **Gson:** it can leave non-null Kotlin fields null.
- **RxJava:** Flow covers it.
- **MockK:** hand-written fakes are clearer.
- **DataStore:** Room holds the data, and the one preference (theme) is a single value in plain `SharedPreferences`.
- **LeakCanary:** not for now.

Kotlin is pinned to 2.4.21 on the buildscript classpath. AGP 9.5 bundles 2.2, which is too old for current kotlinx libraries, and Hilt 2.61 reads Kotlin metadata only up to 2.4, so 2.5 fails.

Build config:
- `applicationId` / `namespace` `com.ajoshua.recipeexplorer`
- `minSdk 26`, `targetSdk`/`compileSdk 37`
- Java 17
- R8 with resource shrinking on `release`
- Gradle version catalog (`gradle/libs.versions.toml`)

---

## 3. Architecture

MVVM with a repository; **Room is the single source of truth**.

```
Fragment (XML + ViewBinding)   renders UiState, forwards user intents
   ▲ StateFlow<UiState>             │ intents
ViewModel                      screen state; logic in small pure functions
   ▲ Flow<…>                        │ suspend calls
RecipeRepository (interface)   decides network vs cache
   ├── RecipeApi (Retrofit)         dummyjson.com
   └── Room DAOs                    what the UI observes
```

### Decisions

- **One `:app` module, packages by feature.** Modules are overkill at this size; the packages are laid out so they could split later.
- **No use-case layer.** The repository plus pure helpers (filter matching, page maths) are enough; another layer would be ceremony.
- **The UI reads only from Room.** The network writes into Room. That gives offline mode, instant details and bookmarks that survive a refresh, from one mechanism.
- **Screen state:** one immutable `UiState` per screen in a `StateFlow`. One-off events (snackbar, navigation) go through a `Channel`. Collection uses `repeatOnLifecycle(STARTED)`.
- **Errors:** every call goes through `safeApiCall` → `AppResult<T>` = `Success | Failure(AppError)`.
  - `AppError` is one of `NoInternet`, `Timeout`, `Server(code)`, `NotFound`, `RateLimited`, `BadData`, `Unknown`.
  - Each maps to a string resource.
- **Pagination:** the repository pages the feed behind a `Mutex` (next `skip` = rows already in the feed); search pages are tracked in the ViewModel.
  - The list asks for the next page 3 rows before the end and stops at `loaded >= total`.
  - A failed page waits for Retry; with filters on, paging is the explicit "Load 10 more".
- **Connectivity:** an app-wide `StateFlow<Boolean>` from `ConnectivityManager.NetworkCallback`. It drives the offline banner and an automatic refresh when the connection returns.
- **DI (Hilt):** `NetworkModule`, `ConnectivityModule`, `DatabaseModule`, `RepositoryModule`, `CoroutinesModule`. Dispatchers are injected so tests can swap them.
- **Navigation:** one Activity with a NavHost and a bottom bar (Recipes, Bookmarks, Completed). A tab always opens on its list; the Recipes list stays underneath, so its search and scroll survive (changed 12 Dec: restoring a recipe page left open in a tab was a dead end, as that page hides the bar). Safe Args passes `recipeId`, which the detail ViewModel reads from `SavedStateHandle`.

### Data model (Room)

| Table | Columns | Role |
|---|---|---|
| `recipes` | id (PK), name, image, cuisine, difficulty, mealTypes, tags, ingredients, instructions, prep/cook minutes, servings, calories, rating, reviewCount, updatedAt | Every recipe ever seen, stored once. Upserted, never wiped by a refresh. Lists use a `TypeConverter` (kotlinx JSON). |
| `feed` | position (PK), recipeId | Browse order. Rewritten on pull-to-refresh. |
| `bookmarks` | recipeId (PK), savedAt | A bookmarked recipe's row is never pruned. |
| `feed_meta` | id = 0, total, lastRefreshedAt | "50 recipes", "saved at 2:41 PM". |
| `cook_progress` | recipeId (PK), updatedAt, ingredientsDone, stepsDone | Ticks of a cook under way ("0,2,5"). Deleted when the cook completes or stops. *(v2)* |
| `completions` | recipeId (PK), timesCompleted, lastCompletedAt | The Completed tab. Never removed with a bookmark. *(v2)* |

- **Pruning:** after a refresh, delete recipes that are in none of `feed`, `bookmarks`, `cook_progress` or `completions`.
- **Migration 1→2** creates the two cook tables; the schema JSON is exported to `app/schemas`.
- **Search results** live in the ViewModel's memory but are also upserted into `recipes`, so details open instantly. **Offline search** is a case-insensitive `LIKE` query on the name only, matching the API.

### Packages (`com.ajoshua.recipeexplorer`)

```
RecipeApp.kt, MainActivity.kt   Hilt app (applies saved theme), NavHost, bottom bar, offline banner
core/prefs/                     ThemePreference (SharedPreferences, System/Light/Dark)
core/network/                   RecipeApi, DTOs, safeApiCall, ConnectivityObserver, NetworkModule
core/database/                  AppDatabase, entities, DAOs, converters, DatabaseModule
core/model/                     Recipe, AppError, AppResult (pure Kotlin)
core/ui/                        skeleton, state views, loadRecipeImage(), Flow/lifecycle helpers
data/                           RecipeRepository + Impl, mappers, Pager
feature/recipes/                list + search + filters: Fragment, ViewModel, adapters, FilterSheet, filter logic
feature/detail/                 DetailFragment, DetailViewModel, ingredient + step adapters
feature/bookmarks/              BookmarksFragment, BookmarksViewModel
```

### UI conventions

- **ViewBinding**, with the binding cleared in `onDestroyView`.
- **Lists:** `ListAdapter` + DiffUtil + stable ids, with a `ConcatAdapter` holding the footer adapter.
- **Images:** loaded only through `ImageView.loadRecipeImage()`, which handles size, placeholder sticker and error fallback.
- **Text:** a `TextAppearance.Recipe.*` scale; no inline `textSize`, `fontFamily` or `textColor`. All copy lives in `strings.xml`.
- **Colours** come from theme attributes, so dark mode is automatic.

---

## 4. Design system: "sunny kitchen"

It mirrors the mockups and is implemented in `colors.xml` / `values-night/colors.xml`, `themes.xml`, `type.xml` and `shapes.xml`.

| Token | Light | Dark | Use |
|---|---|---|---|
| background | `#FFF8EC` | `#1C1726` | Screens |
| surface | `#FFFFFF` | `#2A2337` | Cards, search bar, bottom bar |
| ink (onSurface) | `#2D2340` | `#FFF4E0` | Text, outlines |
| inkSoft | `#5E5470` | `#CFC4DD` | Secondary text |
| outline | `#2D2340` | `#5B4E70` | 2dp strokes |
| shadow | `#2D2340` | `#0D0A12` | 3dp hard offset shadow |
| sunny (primary) | `#FFC93C` | `#FFC93C` | Main buttons, active tab (ink text) |
| mint | `#BDF2DF` | `#1F4D40` | Selected chips, Easy badge, ticked boxes |
| peach | `#FFD9BF` | `#5A3520` | Medium badge |
| grape | `#6A4AF0` | `#B9A6FF` | Bookmarks, text links |
| sky / pink | `#D8ECFF` / `#FFDDE9` | `#23384D` / `#4A2535` | Banners, tags, sticker tiles |

- **No red anywhere.** Swipe-to-remove uses pink; errors use Eggy plus clear copy.
- **Type:**
  - **Fredoka** (headings, buttons, labels): 30/26/24/21/17/15.
  - **Nunito** (body): 16/15/14/13/12, weights 600–800.
  - Both are bundled in `res/font` under the OFL, with the licence file included.
- **Shape:**
  - **Radii:** cards 20dp, chips and buttons fully rounded, thumbnails 16dp.
  - **Hard shadow:** a `layer-list` drawable (ink rect offset 3dp, then the surface with a 2dp ink stroke).
  - **Sticker tilt:** `android:rotation` on thumbnails, alternating −3° to 3°.
- **Illustrations** (vector drawables):
  - **Eggy**, the chef-egg mascot, in 4 moods:
    - happy: header and success
    - sad: errors and a missing recipe
    - search: no results and filters
    - sleepy: empty bookmarks
  - **6 food stickers:** pizza, bowl, cookie, drumstick, salad, curry. They are the image placeholder and error fallback, picked from the recipe's tags and name.
- **Motion:**
  - Bookmark pop: a scale bounce.
  - List items fade in.
  - The skeleton pulses.
  - Everything is reduced or removed when the system's animator scale is 0.

---

## 5. Features and states

Each line maps to a mockup board.

**Recipe list** (Browse row)
- Cards show:
  - a tilted photo
  - name, cuisine and total time
  - rating with review count
  - difficulty badge
  - bookmark toggle
- 10 per page with `limit`/`skip`. Infinite scroll prefetches 3 rows before the end; rows are de-duplicated by id.
- **Footer states:**
  - loading ("Cooking up more recipes…")
  - failed (Eggy sad + Retry, loaded rows stay)
  - end ("You've seen all 50 recipes!")
- **First load:** skeleton cards. **Pull-to-refresh:** a sunny spinner.
- **Offline with cache:** a sky banner, "You're offline. Showing recipes saved at 2:41 PM", then an auto-refresh on reconnect.
- **Failed with no cache:** full-screen sad Eggy, "No connection", Try again.
- **Refresh failed with cache:** a snackbar ("Couldn't refresh. Showing saved recipes." + Retry).

**Search**
- Uses the API `q` parameter.
- 300 ms debounce, trimmed, capped at 60 chars. `flatMapLatest` cancels stale requests. A blank query shows the feed and never calls search.
- Matches the recipe name, ignoring case, with partial words (as the API does).
- Paged like the feed, with its own footer.
- **No results:** searching Eggy + "Clear search". Clearing restores the feed at its scroll position.
- **Offline:** a local search over cached recipes, with a snackbar saying so.

**Filters** (client-side, over loaded recipes only)
- **Quick chips:** Filters (with an active count badge), Easy, Medium, Meal type.
- **Bottom sheet:**
  - Difficulty and Meal type, with options and counts **derived from the loaded data** (the API has no Hard).
  - "Snack" and "Snacks" are merged into one option.
  - Meal type matches if **any** of a recipe's types match.
  - The apply button reads "Show N recipes", and is disabled at 0 with "No matches in loaded recipes".
- **Few matches:** "4 matches in 20 loaded" with Clear filters, plus a dashed card ("30 more are still in the oven") and **Load 10 more**.
- Filters apply to search results too, and survive rotation and process death (`SavedStateHandle`).

**Details**
- A large photo with a wavy edge and floating back and bookmark buttons. Confetti appears only behind the sticker placeholder.
- Cuisine, meal type and difficulty pills, then the name and the rating with tags ("4.6 · 98 reviews · #Pizza #Italian").
- Prep, cook, serves and kcal as colourful tiles.
- **Two tabs, Ingredients and Steps**, each with its count. They're a sunny pill tab bar that **pins under the top bar** when you scroll, so you can jump between them while cooking without scrolling back up.
  - **Ingredients:** a plain list until the recipe is bookmarked and cooking starts; then a checklist with a progress bar ("2 of 6 ticked"), saved in Room (see Cook mode below, which replaced the screen-lifetime ticks first planned here).
  - **Steps:** "6 steps · 35 min total" and the numbered, colourful steps.
  - Each tab keeps its own scroll position, and the selected tab survives rotation (`SavedStateHandle`).
  - **Tap a tab or swipe left and right** to switch.
  - **How it's built:**
    - `CoordinatorLayout` + `AppBarLayout`: the collapsing photo and summary, then a pinned Material `TabLayout`.
    - Under it, a `ViewPager2` with `TabLayoutMediator` and two pages, each a `RecyclerView` that drives the collapse through nested scrolling.
    - The pages are views from one adapter, not fragments, so they share the detail ViewModel without any extra wiring.
- **Collapsed top bar** on scroll: back, name and bookmark. **Bookmark** shows a "Saved to bookmarks!" snackbar with Eggy and View.
- **No share button.** It was dropped to keep the screen focused.
- Reads from Room only, so it opens instantly, works offline and makes no network call.
- **Recipe missing** (its id isn't cached, which shouldn't happen normally): sad Eggy, "This recipe isn't available", and Back to recipes. A safe fallback instead of a crash.

**Bookmarks**
- Newest first, with "3 saved · newest first · work offline" and a count badge on the tab.
- Swipe left reveals a pink Remove, followed by an Undo snackbar.
- **Empty:** sleepy Eggy, "No bookmarks yet", and Browse recipes.

**Theme (light/dark)**
- Every screen supports light and dark through theme attributes.
- There's no Settings page, because there's nothing else to set. Instead, a round outlined button sits in the Recipes header (top right, beside Eggy).
- Tapping it opens a small menu: **System default · Light · Dark**, with the current choice ticked.
  - System default is the first-run choice and follows the phone.
  - The button's icon shows the current choice, and it's labelled "Theme: System default" for screen readers.
- `AppCompatDelegate.setDefaultNightMode()` applies the choice, which is saved in `SharedPreferences` (no new library).
- It's applied in `Application.onCreate()`, so launch never flashes the wrong theme. Changing it recreates the Activity in place, and scroll positions and filters survive through `SavedStateHandle`.

---

### Cook mode and the Completed tab (added after step 14)

- **Locked** (not bookmarked, never completed): plain lists and a card, "Bookmark to start cooking".
- **Ready**: "Ready when you are" with *Start cooking*; a completed recipe says "You've cooked this twice" with *Cook again*, bookmark or not.
- **Cooking**: a pinned "Cooking now · 8 of 12 done" strip; tabs read "Ingredients 3/6 · Steps 0/6". Steps stay locked (dashed card, dimmed) until every ingredient is ticked; then a banner offers *Go to steps*, and the next step is raised with *Up next*. Steps tick in order: a later one says "Finish step 2 first", and unticking one unticks every step after it.
- **Done** = every ingredient and step ticked: a "Bon appétit!" dialog with confetti, which files it under Completed and keeps the bookmark.
- **Removing the bookmark mid-cook** asks "Stop cooking this?" first.
- **Completed tab**: latest first, "Done 2×", its own back stack; sleepy Eggy links to Bookmarks when empty.
- **Bookmarks and Completed** get the Recipes tools (search, Filters, quick chips) over what's stored. No match: *Clear search* and *Search all recipes*.



## 6. API

Checked against the live API on 8 Dec 2026. Base URL: `https://dummyjson.com/`.

### Endpoints we call (2, both from the brief)

| # | Endpoint | Returns | Used by |
|---|---|---|---|
| 1 | `GET recipes?limit=10&skip=N` | `{recipes: [Recipe], total, skip, limit}` | Feed paging |
| 2 | `GET recipes/search?q=…&limit=10&skip=N` | Same envelope | Search paging |

The brief lists three URLs, but two of them are endpoint 1 with a different `skip`. Both endpoints return **full** recipes, so the details screen reads from Room and needs no call of its own.

### Recipe fields

| Field | Example | Use |
|---|---|---|
| `id` | `1` | Room key, details argument |
| `name` | `"Classic Margherita Pizza"` | Card, details |
| `image` | `https://cdn.dummyjson.com/recipe-images/1.webp` | Glide |
| `cuisine` | `"Italian"` | Card, detail pill |
| `difficulty` | `"Easy"` / `"Medium"` | Badge, filter |
| `mealType` | `["Lunch","Dinner"]` | Filter (ANY match) |
| `tags` | `["Pizza","Italian"]` | Detail chips, food-sticker choice |
| `prepTimeMinutes`, `cookTimeMinutes` | `20`, `15` | Card time (sum), detail tiles |
| `servings`, `caloriesPerServing` | `4`, `300` | Detail tiles |
| `rating`, `reviewCount` | `4.6`, `98` | Card, details |
| `ingredients` | `["Pizza dough", …]` | Checklist |
| `instructions` | `["Preheat the oven…", …]` | Numbered steps |
| `userId` | `166` | Not used |

Every field is decoded as optional, with safe defaults in the mapper, so a missing or null field never crashes the app. A recipe with no `id` is dropped.

### Behaviour that shapes the app

- **Paging:** `total` is 50, so there are 5 pages. `skip ≥ total` returns `recipes: []` and `limit: 0`, not an error. The pager stops at `loaded ≥ total` and never makes that call.
- **Search matches the name only**, ignoring case, and partial words count: `chick` finds 10, `CHICKEN` finds 8, and `italian` finds only the 2 recipes with "Italian" in the name. **Offline search matches the name only too**, so results agree online and offline.
- **A blank `q` returns all 50.** A blank or whitespace query never calls search; it shows the feed.
- **No results** returns `total: 0` with an empty list, which leads to the empty state, not an error.
- **404** comes with a `{"message": "…"}` body. Our two endpoints shouldn't return one, but `safeApiCall` still maps it to `AppError.NotFound` so nothing crashes if they ever do.
- **Rate limit:** `x-ratelimit-limit: 100` per window. A 429 maps to `AppError.RateLimited` ("Too many requests, try again in a moment"). Debounced search and one-request-at-a-time paging keep us well under it.
- **JSON responses carry an `ETag`**, so OkHttp's cache can revalidate instead of downloading again.
- **A page of 10 is about 8.6 KB**, so we fetch full recipes and don't trim with `select=`. That's what lets details open instantly and offline.
- **Images are 1000×1000 WebP, about 105 KB each, served with `Cache-Control: no-store`.** HTTP caching doesn't help, so **Glide's memory and disk cache is the image cache** (it ignores HTTP headers). Glide must also downsample to the view's size; a full 1000 px bitmap in an 84 dp thumbnail wastes about 4 MB of memory.

### Data facts

- `difficulty` is only ever Easy (30) or Medium (20); there's no Hard.
- `mealType` contains both "Snack" and "Snacks", which are merged into one filter option. 16 recipes have several meal types.
- Ingredients have **no quantities** ("Pizza dough"), so there's no servings scaler.

### Endpoints we deliberately don't use

- `recipes/{id}` (a single recipe): the list and search already return full recipes, so details read from the local cache. That's one less call and one less error path, and offline works for free.
- `recipes/meal-type/{type}` (server-side filtering): the brief requires filtering on the phone.
- `recipes/tags`: filters are built from the loaded data.
- `sortBy`/`order`: sorting isn't in the brief.
- `select=`: trimming fields would break offline details.

---

## 7. Security, performance, accessibility

**Security**
- HTTPS only (`networkSecurityConfig` with cleartext off).
- HTTP body logging only in debug.
- R8 + resource shrinking on release, with keep rules for serialization.
- `allowBackup` excludes the database (`data_extraction_rules.xml`).
- Only the launcher Activity is exported.
- The search query is length-capped and encoded by Retrofit.
- No secrets exist (the API is public).

**Performance**
- One shared OkHttpClient (15 s timeouts, 10 MB HTTP cache).
- Glide loads at view size with a memory and disk cache. Source images are 1000 px and the CDN says `no-store`, so Glide's cache is the only image cache.
- DiffUtil, stable ids and `setHasFixedSize`.
- Room queries run off the main thread.
- No work in `onBindViewHolder` beyond binding.

**Accessibility**
- 48dp touch targets.
- `contentDescription` on every image and icon button.
- Ratings are read as "4.6 out of 5, 98 reviews".
- Text scales with the system font size (sp, wrap_content heights).
- Colour contrast is at least 4.5:1 in both themes.

---

## 8. Testing strategy

| Layer | Tool | What |
|---|---|---|
| `safeApiCall`, `RecipeApi` | MockWebServer | 200, 404, 429, 500, timeout, malformed JSON, missing fields → the right `AppError` or safe defaults |
| Room DAOs | Robolectric + in-memory DB | upsert, feed rewrite keeps bookmarks, pruning, offline search |
| Repository + Pager | fakes + coroutines-test | paging stops at total, no double requests, offline fallback |
| ViewModels | Turbine | state sequences: loading → content → error; filter + search combinations |
| Filter logic | plain JUnit | ANY-match, Snack/Snacks merge, counts |
| UI | Espresso + Hilt testing | list → details → bookmark → bookmarks tab |

CI: GitHub Actions runs `assembleDebug`, `testDebugUnitTest`, `lintDebug` and `assembleRelease` on every push, and the Espresso tests on an API 35 emulator.

---

## 9. Implementation steps

Each step ends with **you test it**, then commit and push.

| # | Step | Done when / what you test |
|---|---|---|
| 0 | **Plan + CLAUDE.md** (this) | You've read and agreed the plan. |
| 1 | **Project setup**: rename the package to `com.ajoshua.recipeexplorer`, minSdk 26, Java 17, version catalog with all libraries, Hilt application, KSP, serialization plugin, release R8, network security config, `.gitignore` | App builds and launches an empty screen; `./gradlew assembleDebug assembleRelease` passes. |
| 2 | **Design system**: colours (light/dark), fonts, TextAppearance scale, shapes and hard-shadow drawables, button/chip/card styles, Eggy and the food-sticker vector drawables | A temporary showcase screen shows buttons, chips, a card, Eggy's moods and stickers in light and dark. |
| 3 | **App shell**: splash, single Activity, nav graph, bottom bar (Recipes/Bookmarks) with placeholder screens, edge-to-edge, `ThemePreference` applied at startup | Tabs switch, back works per tab, system bars are drawn correctly, and the app follows the phone's dark mode. |
| 4 | **Network layer**: DTOs, `RecipeApi`, OkHttp/Retrofit module, `safeApiCall` + `AppError`, connectivity observer | MockWebServer tests pass; a debug log shows the first page fetched. |
| 5 | **Database**: entities, DAOs, converters, `AppDatabase` | DAO tests pass. |
| 6 | **Repository + Pager**: refresh, load more, search, offline fallback, bookmarks | Repository and Pager tests pass. |
| 7 | **Recipe list UI**: header with the theme button and menu, cards, footer states, skeleton, pull-to-refresh, offline banner, full-screen error | Scroll all 50; airplane mode shows the banner and saved data; a fresh install offline shows the error; Retry works; the theme menu switches and survives a restart. |
| 8 | **Search** | Typing debounces, "chicken" pages, "lasagne" shows empty, clearing restores the list, offline search works. |
| 9 | **Filters**: quick chips, bottom sheet, few-matches card | Counts match the loaded data, ANY-match works, Load more finds new matches, rotation keeps the filters. |
| 10 | **Details** | Opens instantly (offline too); the tab bar pins on scroll; tap or swipe switches tabs and each keeps its position; checklist and progress; bookmark snackbar; missing-recipe fallback. |
| 11 | **Bookmarks** | Toggle from list and details, swipe with undo, empty state, survives an app restart. |
| 12 | **Polish**: motion, dark-mode pass, accessibility pass (TalkBack, font scale), app icon | Walk every mockup board against the app. |
| 13 | **UI tests + CI** | The GitHub Actions run is green. |
| 14 | **README** (setup, architecture, decisions, edge cases, assumptions, AI workflow, screenshots) + release check | README reads well cold; the release APK installs and runs. |
| 15 | **Room v2**: `cook_progress`, `completions`, migration | DAO and repository tests pass; a v1 install upgrades with its bookmarks. |
| 16 | **Completed tab** + status chips on cards | Third tab with its own back stack; "Done 2×" and "Cooking 3/15" chips; empty state links to Bookmarks. |
| 17 | **Cook mode** on details: locked / ready / cooking card, pinned progress strip, steps locked until every ingredient, *Up next*, "Bon appétit!", stop-cooking confirm | A full cook lands in Completed; ticks survive leaving the screen; cook again from Completed. |
| 18 | **Search + filters on Bookmarks and Completed** (local), shared filter sheet and chip row | "1 of 3 matches", no-match state, *Search all recipes* hands the words to Recipes; offline works. |
| 19 | **UI tests + docs** for 15–18 | 8 UI tests green; README, plan and screenshots updated. |
| 20 | **Review fixes** (after 19): steps tick in order; labels centred on each control's visible face; tabs open on their list; photo collapses with animations off; step numbers centred on their text | 9 UI tests green three runs in a row; every control within 0.6dp of centre on the emulator; screenshots recaptured. |

---

## 10. Assumptions and open points

- "No third-party libraries required" is read as *not needed*, not *forbidden*. Retrofit, OkHttp and Glide are used deliberately, and the README says why.
- Filtering only covers loaded recipes, as the brief says. The few-matches card makes that visible instead of surprising.
- Bookmarks are local to the device; there are no accounts.
- Ingredient ticks reset when you leave the screen; this could be persisted later.
- Food-sticker choice is a simple keyword match on tags and name, with pizza as the default.

---

## 11. How AI was used (README section, written at the end)

- The plan, mockups and code were produced with Claude Code, step by step, with each step reviewed and tested by me before committing.
- What I decided versus what the AI drafted, and where I corrected it.
- Guardrails: this plan, `CLAUDE.md` rules, tests per layer, CI.
