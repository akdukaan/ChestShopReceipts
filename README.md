# ChestShopReceipts

A [ChestShop](https://github.com/ChestShop-authors/ChestShop-3) addon that lets players look up what they have bought.

    /receipts [page]

Each receipt shows the time, quantity, item (hover for its details), shop owner and total price, newest first.
Aliases: `/receipt`, `/csreceipts`. Permission: `chestshopreceipts.use` (everyone by default).

- Needs Paper 1.21+ and Java 21+.
- Only purchases made while the plugin is installed are recorded. Selling to a shop is not.
- Receipts are stored in `plugins/ChestShopReceipts/receipts.db` (SQLite). Owners are stored by UUID and shown by
  their current name.
- Wording, colours, page size, date format and time zone are set in `config.yml`; restart to apply changes.
- Sends anonymous usage statistics to [bStats](https://bstats.org/plugin/bukkit/ChestShopReceipts/36391).
  Server owners can opt out in `plugins/bStats/config.yml`.

## Building

    ./gradlew build

The jar is written to `build/libs/`. Gradle 8.14 itself needs Java 24 or older to run.

## License

[GPL-3.0](LICENSE)
