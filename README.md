# EventSwiateczny2026 - Przedmioty z wydarzenia świątecznego 2026

Plugin na Paper 1.21.4+ (Java 21) z 5 przedmiotami eventowymi:
Miecz Lodowego Mikołaja, Łuk Elfa, Czapka Mikołaja, Śnieżka Chaosu, Totem Zimowej Mocy.
Umiejętności działają w samym pluginie (nie potrzeba ExecutableItems).

## Budowanie
    mvn clean package
Gotowy plik: target/EventSwiateczny2026.jar -> wrzuć do folderu plugins/.

## Texture pack
Paczka: EventSwiateczny2026-resourcepack.zip (osobny plik).
Wrzuć ją na hosting z bezpośrednim linkiem i ustaw w server.properties:
    resource-pack=https://twoj-link/EventSwiateczny2026-resourcepack.zip
    resource-pack-sha1=<sha1 paczki>
    require-resource-pack=true
Plugin ustawia na przedmiotach item_model "event2026:<id>", które paczka podmienia.

## Komendy (uprawnienie event2026.admin)
    /event2026 list | menu | give <id> [gracz] [ilość] | giveall [gracz] | reload
Aliasy: /swieta2026, /e2026. Menu ma tytuł "Przedmioty z wydarzenia świątecznego 2026".

## Edycja
- items.yml  - nazwy, enchanty, atrybuty i opisy (lore) w stylu "» ..." z kolorami &.
- config.yml - napis o evencie, czasy, cooldowny, promień totemu, lista łupów z prezentów.
Po zmianach: /event2026 reload.

## Uwagi
- Czapka to skórzany hełm farbowany na czerwono; biały pompon widać w ikonie (item_model),
  a na głowie gracza dopiero z własnym modelem pancerza w paczce.
- Łuk ma jedną teksturę (bez animacji naciągania).
- item_model wymaga klienta i serwera 1.21.4+.
