class_name Menus
## Every menu card and what its buttons do. `g` is the running game (main.gd).

static func _on_off(key: String) -> String:
	return Lang.t("চালু", "On") if Save.get_v(key) else Lang.t("বন্ধ", "Off")

static func _back(action := "menu") -> Array:
	return [Lang.t("ফিরে যাও", "Back"), action]

static func main_menu(g) -> void:
	var rows := []
	if g.paused_session():
		rows.append([Lang.t("▶  আগের যাত্রা চালিয়ে যাও", "▶  Continue the last drive"), "resume"])
	rows.append_array([
		[Lang.t("ক্যারিয়ার মোড", "Career Mode"), "career"],
		[Lang.t("সিঙ্গেল প্লেয়ার", "Single Player"), "single"],
		[Lang.t("রেস মোড", "Race Mode"), "races"],
		[Lang.t("মাল্টিপ্লেয়ার", "Multiplayer"), "multi"],
		[Lang.t("গ্যারেজ", "Garage"), "garage"],
		[Lang.t("সেটিংস", "Settings"), "settings"],
	])
	if Ads.available():
		rows.insert(rows.size() - 1, _ad_row())
	if g.update_url != "":
		rows.insert(0, [Lang.t("নতুন আপডেট %s নামাও", "Download update %s") % g.update_version, "update"])
	rows.append([Lang.t("বের হও", "Exit"), "quit"])
	g.ui.card("CARZ", rows, true, Lang.t("লেভেল %d  •  কয়েন %d  •  %d/%d শহর", "Level %d  •  Coins %d  •  %d/%d cities") % [
		Save.level(), Save.get_v("coins"), Save.get_v("visited").size(), Data.CITIES.size()])

static func single(g) -> void:
	var rows := [[Lang.t("▶  যেখানে খুশি ঘোরো (শহর থেকে শহর)", "▶  Free drive (city to city)"), "play:free:free"]]
	for id in RealMap.ORDER:
		rows.append([RealMap.title(id), "play:route:" + id])
	rows.append(_back())
	g.ui.card(Lang.t("সিঙ্গেল প্লেয়ার", "Single Player"), rows, true, Lang.t("আসল রাস্তা, আসল দূরত্ব", "Real roads, real distances"))

const RACES := [["free", 2500], ["airport", 5000], ["purbachal", 11000], ["setu", 8000]]

static func race_title(id: String, dist: float) -> String:
	var name: String = Lang.t("শহরের রাস্তা", "City streets")
	if id == "airport":
		name = Lang.t("এলিভেটেড এক্সপ্রেসওয়ে", "Elevated Expressway")
	elif id == "purbachal":
		name = Lang.t("পূর্বাচল ৩০০ ফুট", "Purbachal 300 feet")
	elif id == "setu":
		name = Lang.t("পদ্মা সেতু", "Padma Bridge")
	return "%s  •  %.1f %s" % [name, dist / 1000.0, Lang.t("কিমি", "km")]

static func races(g) -> void:
	var rows := []
	for r in RACES:
		rows.append([race_title(r[0], r[1]), "play:race:%s:%d" % [r[0], r[1]]])
	rows.append(_back())
	g.ui.card(Lang.t("রেস মোড", "Race Mode"), rows, true, Lang.t("৩ জন প্রতিদ্বন্দ্বী  •  ১ম ৮, ২য় ৫, ৩য় ৩ কয়েন", "3 rivals  •  8, 5, 3 coins"))

static func career(g) -> void:
	var at: int = Save.get_v("career")
	var rows := []
	for i in Career.MISSIONS.size():
		var m: Dictionary = Career.MISSIONS[i]
		var mark := "✓ " if i < at else ("▶ " if i == at else "— ")
		rows.append(["%s%d. %s" % [mark, i + 1, Lang.t(m.bn, m.en)], "mission:%d" % i, i <= at])
	rows.append(_back())
	g.ui.card(Lang.t("ক্যারিয়ার", "Career"), rows, true, Lang.t("%d/%d মিশন শেষ", "%d/%d missions done") % [mini(at, Career.MISSIONS.size()), Career.MISSIONS.size()])

static func multi(g) -> void:
	var net: Net = g.net
	if net.hosting:
		var rows := []
		for r in RACES.slice(1):
			rows.append([Lang.t("শুরু: ", "Start: ") + race_title(r[0], r[1]), "netgo:%s:%d" % [r[0], r[1]], net.players.size() > 1])
		rows.append([Lang.t("বন্ধ করো", "Stop hosting"), "net_close"])
		g.ui.card(Lang.t("তুমি হোস্ট", "You are hosting"), rows, true, Lang.t("যোগ দিয়েছে: %d জন\nতোমার IP: %s", "Joined: %d\nYour IP: %s") % [net.players.size() - 1, ", ".join(Net.addresses())])
	elif net.connected:
		g.ui.card(Lang.t("যুক্ত হয়েছ", "Connected"), [[Lang.t("বের হয়ে যাও", "Leave"), "net_close"]], true, Lang.t("হোস্ট রেস শুরু করলে খেলা শুরু হবে", "The race begins when the host starts it"))
	else:
		var rows := [[Lang.t("হোস্ট করো", "Host a game"), "net_host"], [Lang.t("গেম খোঁজো", "Find games"), "net_find"]]
		for ip in net.found:
			rows.append([Lang.t("যোগ দাও: ", "Join: ") + ip, "net_join:" + ip])
		rows.append([Lang.t("লেখা IP তে যোগ দাও", "Join the typed IP"), "net_typed"])
		rows.append(_back("net_close"))
		g.ui.card(Lang.t("মাল্টিপ্লেয়ার", "Multiplayer"), rows, true, Lang.t("সবাই একই Wi-Fi বা হটস্পটে থাকবে", "Everyone on the same Wi-Fi or hotspot"), Lang.t("হোস্টের IP (ঐচ্ছিক)", "Host's IP (optional)"))

static func _ad_row() -> Array:
	var label := Lang.t("▶ বিজ্ঞাপন দেখুন +৫ কয়েন", "▶ Watch Ad +5 Coins")
	if Ads.busy():
		label = Lang.t("বিজ্ঞাপন লোড হচ্ছে…", "Loading advertisement...")
	return [label, "ad_coins", not Ads.busy()]

## After a crash: start over, or watch an ad and carry on from here.
static func crash(g) -> void:
	var rows := [[Lang.t("↻  আবার শুরু করো", "↻  Retry"), "restart"]]
	if Ads.available():
		var label := Lang.t("▶  বিজ্ঞাপন দেখে চালিয়ে যাও", "▶  Watch an ad to continue")
		if Ads.busy():
			label = Lang.t("বিজ্ঞাপন লোড হচ্ছে…", "Loading advertisement...")
		rows.append([label, "ad_continue", not Ads.busy()])
	rows.append([Lang.t("মূল মেনু", "Main menu"), "menu"])
	g.ui.card(Lang.t("ধাক্কা লেগেছে!", "You crashed!"), rows, false)

static func report(g) -> void:
	g.ui.card(Lang.t("গেম হঠাৎ বন্ধ হয়েছিল", "The game closed unexpectedly"), [
		[Lang.t("রিপোর্ট কপি করো", "Copy the report"), "copy_report"],
		_back(),
	], false, Lang.t("রিপোর্ট কপি করে ডেভেলপারকে পাঠাও", "Copy the report and send it to the developer"))

static func settings(g) -> void:
	var rows := [
		[Lang.t("গ্রাফিক্স  ▶", "Graphics  ▶"), "graphics"],
		[Lang.t("সাউন্ড ও গান  ▶", "Sound and songs  ▶"), "sound"],
		["ভাষা / Language:  " + Lang.t("বাংলা", "English"), "language"],
		[Lang.t("কন্ট্রোল:  ", "Controls:  ") + Lang.t.callv(g.CONTROLS.get(Save.get_v("controls"), g.CONTROLS.BUTTONS)), "set:controls"],
		[Lang.t("নিজে থেকে গ্যাস:  ", "Auto throttle:  ") + _on_off("autoThrottle"), "set:autoThrottle"],
		[Lang.t("আপডেট চেক করো", "Check for update"), "check"],
		[Lang.t("ক্রেডিট ও লাইসেন্স", "Credits and licences"), "credits"],
	]
	if Ads.available() and Ads.plugin.isPrivacyOptionsRequired():
		rows.append([Lang.t("বিজ্ঞাপনের প্রাইভেসি অপশন", "Ad privacy options"), "ad_privacy"])
	rows.append(_back())
	g.ui.card(Lang.t("সেটিংস", "Settings"), rows, true, Lang.t("ভার্সন ", "Version ") + str(ProjectSettings.get_setting("application/config/version", "")), "", true)

static func graphics(g) -> void:
	g.ui.card(Lang.t("গ্রাফিক্স", "Graphics"), [
		[Lang.t("কোয়ালিটি:  ", "Quality:  ") + Lang.t.callv(Quality.NAMES[Save.get_v("quality")]), "set:quality"],
		[Lang.t("সর্বোচ্চ FPS:  ", "FPS limit:  ") + str(Save.get_v("fps")), "set:fps"],
		[Lang.t("FPS দেখাও:  ", "Show FPS:  ") + _on_off("showFps"), "set:showFps"],
		[Lang.t("সময়:  ", "Time:  ") + Lang.t.callv(g.TIMES.get(Save.get_v("time"), g.TIMES.DAY)), "set:time"],
		_back("settings"),
	], true, Lang.t("গেম আটকালে লো বা মিডিয়াম দাও", "If it stutters, choose Low or Medium"), "", true)

static func sound(g) -> void:
	var rows := [
		[Lang.t("মিউজিক:  ", "Music:  ") + _on_off("music"), "set:music"],
		[Lang.t("গান:  ", "Track:  ") + Songs.title(g.track()).left(24), "set:track"],
		[Lang.t("+ ফোন থেকে নিজের গান যোগ করো", "+ Add your own songs from the phone"), "songs_add"],
	]
	if not Songs.mine().is_empty():
		rows.append([Lang.t("নিজের সব গান সরাও (%d)", "Remove your songs (%d)") % Songs.mine().size(), "songs_clear"])
	rows.append([Lang.t("ইফেক্ট:  ", "Effects:  ") + _on_off("effects"), "set:effects"])
	rows.append(_back("settings"))
	g.ui.card(Lang.t("সাউন্ড", "Sound"), rows, true, Lang.t("MP3, OGG বা WAV — যেমন তোমার প্রিয় বাংলা গান", "MP3, OGG or WAV — your favourite songs"), "", true)

static func credits(g) -> void:
	g.ui.card(Lang.t("ক্রেডিট", "Credits"), [
		["GitHub: mahfuz0712", "link:https://github.com/mahfuz0712"],
		["Facebook: mahfuzrahman0712", "link:https://www.facebook.com/mahfuzrahman0712"],
		_back("settings")], false,
		Lang.t("গেমটি বানিয়েছেন\n", "A game by\n") + "Mohammad Mahfuz Rahman\n" +
		"Car Concept: Eric Chadwick, DGG (CC BY 4.0, changed)\nMicrosoft Rocketbox (MIT) • Hind Siliguri (OFL) • Godot (MIT)\nRoutes: Wikipedia, news; approximate. Not affiliated.", "", true)

static func garage(g) -> void:
	var c: Array = Data.CARS[g.garage_index]
	var owned: bool = Save.get_v("owned").has(c[0])
	var label := Lang.t("বেছে নাও", "Select")
	var ok := true
	if Save.get_v("car") == c[0]:
		label = Lang.t("✓ চালু আছে", "✓ Selected")
		ok = false
	elif not owned:
		if Save.level() < c[10]:
			label = Lang.t("লেভেল %d এ খুলবে", "Unlocks at level %d") % c[10]
			ok = false
		else:
			label = Lang.t("কিনো — %d কয়েন", "Buy — %d coins") % c[9]
			ok = Save.get_v("coins") >= c[9]
	var rows := [[label, "buy", ok], [Lang.t("পরের গাড়ি  ▶", "Next car  ▶"), "car_next"], [Lang.t("◀  আগের গাড়ি", "◀  Previous car"), "car_prev"]]
	if owned:
		var coins: int = Save.get_v("coins")
		var fuel := Save.wear("fuel", c[0])
		var tyres := Save.wear("tyres", c[0])
		rows.append([Lang.t("⛽ পেট্রোল ভরো (আছে %d%%) — %d কয়েন", "⛽ Refill petrol (%d%% left) — %d coins") % [roundi(fuel * 100.0), Data.refill_cost(fuel)], "refill", fuel < 0.99 and coins >= Data.refill_cost(fuel)])
		rows.append([Lang.t("🛞 টায়ার বদলাও (আছে %d%%) — %d কয়েন", "🛞 New tyres (%d%% left) — %d coins") % [roundi(tyres * 100.0), Data.TYRES], "tyres", tyres < 0.9 and coins >= Data.TYRES])
		var on: String = Save.get_v("lights").get(c[0], "std")
		var next: Array = Data.next_light(on)
		var have: bool = next[0] == "std" or Save.get_v("lights_owned").get(c[0], []).has(next[0])
		var price: String = "" if have else " — %d %s" % [next[2], Lang.t("কয়েন", "coins")]
		rows.append([Lang.t("💡 হেডলাইট বদলাও: ", "💡 Headlights: ") + Lang.t.callv(next[1]) + price, "lights", have or coins >= next[2]])
		rows.append([Lang.t("রং বদলাও", "Change paint"), "paint"])
	if Ads.available():
		rows.append(_ad_row())
	rows.append(_back("garage_back"))
	g.ui.card(c[1], rows, true,
		Lang.t("স্পিড %d km/h  •  পিকআপ %d\nব্রেক %d  •  গ্রিপ %.1f  •  কয়েন %d", "Top %d km/h  •  Pickup %d\nBrake %d  •  Grip %.1f  •  Coins %d") % [int(c[2] * 2.7), c[3], c[4], c[5], Save.get_v("coins")])

static func pause(g) -> void:
	var rows := [[Lang.t("▶  চালিয়ে যাও", "▶  Resume"), "resume"]]
	if g.mode == "free":
		for n in Data.neighbours(g.route.leg_at(g.s).from):
			rows.append([("✓ " if n[0] == g.next_city else "") + Lang.t("গন্তব্য: %s  (%s কিমি)", "Go to %s  (%s km)") % [Lang.city(n[0]), Lang.number(n[1])], "go:" + n[0]])
	elif g.mode != "net":
		rows.append([Lang.t("আবার শুরু করো", "Restart"), "restart"])
	rows.append([Lang.t("মূল মেনু", "Main menu"), "menu"])
	g.ui.card(Lang.t("বিরতি", "Paused"), rows, false)

static func result(g, title: String, note: String) -> void:
	var rows := []
	if g.mode == "career":
		if Save.get_v("career") > g.mission and g.mission + 1 < Career.MISSIONS.size():
			rows.append([Lang.t("পরের মিশন  ▶", "Next mission  ▶"), "mission:%d" % (g.mission + 1)])
	if g.mode != "net":
		rows.append([Lang.t("আবার খেলো", "Play again"), "restart"])
	rows.append([Lang.t("মূল মেনু", "Main menu"), "menu"])
	g.ui.card(title, rows, false, note)
