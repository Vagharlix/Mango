<p align="center">
  <img src="docs/assets/logo.svg" width="128" alt="Mango logo: an orange mango with a green leaf on a dark rounded square">
</p>

<h1 align="center">Mango</h1>

<p align="center">
  <b>Your meals and groceries planned for you, on your phone, without internet.</b><br>
  A zero-waste meal planner with 163 portion-checked recipes, a pantry that knows what expires first, and one shopping list. No account, no server, no tracking.
</p>

<p align="center">
  <a href="https://github.com/Vagharlix/Mango/releases/latest"><img alt="Latest version" src="https://img.shields.io/github/v/release/Vagharlix/Mango?include_prereleases&label=version&color=FFA62B"></a>
  <a href="https://github.com/Vagharlix/Mango/actions/workflows/android.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/Vagharlix/Mango/android.yml?label=build"></a>
  <a href="#install-in-30-seconds"><img alt="Android 8.0 and newer" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84"></a>
  <a href="#works-offline"><img alt="100% offline" src="https://img.shields.io/badge/100%25-offline-2ea44f"></a>
  <a href="#works-offline"><img alt="No account" src="https://img.shields.io/badge/account-none-222637"></a>
  <a href="docs/nutrition.md"><img alt="Every rule sourced" src="https://img.shields.io/badge/rules-research%20sourced-FFA62B"></a>
</p>

<p align="center">
  <a href="#install-in-30-seconds">Install</a> ·
  <a href="#features">Features</a> ·
  <a href="#your-first-week">First week</a> ·
  <a href="#faq">FAQ</a> ·
  <a href="docs/nutrition.md">Nutrition science</a> ·
  <a href="docs/meals.md">Meal planner</a> ·
  <a href="https://github.com/Vagharlix/Mango/issues">Report a bug</a>
</p>

<p align="center">
  <img src="docs/assets/meals.png" width="250" alt="The Meals tab on grocery day, with the kitchen prep card for a whole chicken">
  <img src="docs/assets/grocery.png" width="250" alt="The shopping list with a whole chicken and what it breaks down into">
  <img src="docs/assets/recipes.png" width="250" alt="The Boeuf Bourguignon recipe page: quantities for one serving, energy and macros, ingredients">
</p>

> **Looking for the climbing training?** It has its own app since Mango 2.0: [Klimb](https://github.com/Vagharlix/Klimb). In Mango, *Options → Climbing moved to Klimb* saves your climbing data to a file that Klimb restores.

## Install in 30 seconds

1. Download **Mango-vX.Y.Z.apk** from the [latest release](https://github.com/Vagharlix/Mango/releases/latest).
2. Open it on your phone (Android 8.0 or newer). Allow installing unknown apps if your phone asks.
3. Create your profile: age, height, weight. The week's menu is ready right away.

To update, install the new version over the old one: your data stays.

## Features

### Meals that fit you

- **Daily targets**: calories from your body and activity, protein from 1.6 to 2.2 g/kg as you choose, then carbs, fat, fibre, vitamin C and omega-3.
- **Zero waste**: recipes are chosen for what's in your pantry and what expires first. Skip a meal and the next days use up its ingredients.
- **Simple weeks**: long recipes are batch cooked for 2 to 4 meals, 2 breakfasts rotate, and interchangeable foods are merged, so a typical week has about a third fewer different items to buy.
- **Never the same dish two days in a row**, and your choices of carbs (rice, pasta, potatoes…) and meats are respected.
- **163 recipes** sized for one person, including French, Italian, Japanese, Chinese and Southeast Asian classics with a link to the original. Remove any recipe in one tap, write your own.

### A smarter shopping list

<p align="center">
  <img src="docs/assets/chicken.gif" width="300" alt="Whole chicken in three steps: the bird on the shopping list, the kitchen prep card telling where each piece goes, and the pieces in the pantry, some frozen">
  <img src="docs/assets/kitchen.png" width="300" alt="Options, Kitchen: whole chicken mode, bird size and the appliances you have">
</p>

- **Whole chicken**: Mango can buy whole birds and plan every piece: breasts, thighs, drumsticks and wings over the week or in one pot, the frame turned into stock, the rest frozen. Pieces are counted, not weighed.
- **Kitchen prep card**: how to break down the bird, when to make stock, what to thaw tonight, what to freeze before it goes off.
- **Barcode pantry**: scan products into the pantry. Unknown barcodes are looked up on Open Food Facts once, then work offline.
- **Spice rack**: spices, sauces and stock you keep stocked never clutter the list.
- **Can't find it?**: pick a replacement in the shop and the week's meals follow.

### Works offline

Everything runs on the phone: the nutrition targets and the meal planner are plain Kotlin code, not AI. No account, no ads, nothing sent anywhere. The only optional internet use is looking up an unknown barcode on Open Food Facts.

Your data stays yours: **Options → Backup & restore** saves it to a file you choose, and can keep that file up to date after every change.

## Your first week

1. **Profile**: enter your body data, your activity level and your protein target.
2. **Food preferences**: in Options, set your dislikes and allergies, the carbs and meats you eat, and your kitchen appliances.
3. **Grocery day**: review the menu in the Grocery tab, swap what you don't fancy, then tick items as you shop. They go straight into the pantry.
4. **Every day**: tap *Cooked* or *Skip / Dining out* on each meal.

## FAQ

<details>
<summary><b>My phone blocks the installation</b></summary>

Android asks for permission the first time you install an app outside the Play Store. Allow it for the app you used to open the file (Files, Chrome…), then open the APK again.
</details>

<details>
<summary><b>Android says the app can't be updated</b></summary>

The installed app was signed with a different key (for example a test build). Save a backup in **Options → Backup & restore**, uninstall the old app, install the new one, then choose *Restore a backup* on the welcome screen. Releases are all signed with the same key, so later updates install over each other.
</details>

<details>
<summary><b>Where is my data, and how do I move it to a new phone?</b></summary>

Everything is stored inside the app on your phone. In **Options → Backup & restore**, save a backup file (or turn on auto-save) to a folder such as Downloads. On the new phone, install Mango and choose *Restore a backup* on the welcome screen.
</details>

<details>
<summary><b>Where did the climbing training go?</b></summary>

Into its own app, [Klimb](https://github.com/Vagharlix/Klimb). Mango 2.0 keeps your climbing settings and test results aside: **Options → Climbing moved to Klimb** saves them to a file, and *Restore a backup* on Klimb's welcome screen brings them in. Backups made with Mango 1 work too.
</details>

<details>
<summary><b>Where do the rules and numbers come from?</b></summary>

From nutrition research: ISSN and ACSM position stands, Mifflin-St Jeor, USDA FoodData Central and others. Every rule and its source is listed in [docs/nutrition.md](docs/nutrition.md) and [docs/meals.md](docs/meals.md).
</details>

<details>
<summary><b>What about iPhone?</b></summary>

Not available for now.
</details>

## Report a bug or suggest an idea

Open an [issue](https://github.com/Vagharlix/Mango/issues) with a screenshot and your version (shown in **Options → About & sources**).

## Documentation

- [Nutrition targets](docs/nutrition.md): how the daily targets are worked out, and the source of every rule.
- [Meals, grocery and pantry](docs/meals.md): how recipes are scored, batch cooking, the shopping list, whole chicken, barcodes.
- [Development](docs/development.md): project layout, build and test, backup format.

## Built with AI

Mango was created with the help of AI.

I reviewed every plan and set the direction for how the program works.

The logo is AI-generated. If you are an artist and want to contribute to open source, feel free to make a real logo.

## Credits

- Food data: **[USDA FoodData Central](https://fdc.nal.usda.gov)** and **[Open Food Facts](https://world.openfoodfacts.org)** (ODbL).
- Recipes written after the classics of Felicity Cloake, GialloZafferano, Marmiton, Just One Cookbook, The Woks of Life, Fuchsia Dunlop, Hot Thai Kitchen, Andrea Nguyen, RecipeTin Eats and Andy Cooks.

---

<sub>For personal use. Mango gives general nutrition guidance, not medical advice.</sub>
