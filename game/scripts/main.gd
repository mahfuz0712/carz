extends Node3D
## The game: driving, traffic, trips between cities, progress and menus.

const LATEST := "https://api.github.com/repos/mahfuz0712/carz/releases/latest"
const CAMERAS := [["পেছন থেকে", "Chase"], ["গাড়ির ভেতর", "Cockpit"], ["বনেট", "Bonnet"], ["দূর থেকে", "Far"]]
const CONTROLS := {"BUTTONS": ["বাটন", "Buttons"], "GYRO": ["ফোন কাত করে", "Tilt"], "MOUSE": ["মাউস", "Mouse"], "GAMEPAD": ["গেমপ্যাড", "Gamepad"]}
const BOOT_MARK := "user://starting"
const TIMES := {"DAY": ["দিন", "Day"], "EVENING": ["বিকেল", "Evening"], "NIGHT": ["রাত", "Night"]}

var started := false
var route: Route
var world: World
var ui: UI
var env := Environment.new()
var sun := DirectionalLight3D.new()
var camera := Camera3D.new()
var sky_mat := ShaderMaterial.new()
var cabin := OmniLight3D.new()

var car := {}
var car_node: Node3D
var spec: Array
var wheels_at: Array = []
var lamps: Array = []

var s := 60.0
var x := 2.2
var speed := 0.0
var yaw := 0.0
var steer := 0.0
var nitro := 1.0
var shake := 0.0
var driving := false
var next_city := ""
var previous_city := ""
var traffic: Array = []
var menu_angle := 0.0
var garage_index := 0
var update_url := ""
var update_version := ""
var _second := 0.0
var _crash_wait := 0.0
var _level := 1
var _rng := RandomNumberGenerator.new()
var _sounds := {}
var _music := AudioStreamPlayer.new()
var _engine := AudioStreamPlayer.new()
var _http := HTTPRequest.new()

# the drive in progress: "free", "route", "race", "career" or "net"
var mode := "free"
var route_id := "free"
var mission := -1
var race: Race
var net := Net.new()
var garage: Garage
var busy := false      # a new road is loading
var live := false      # a drive has started and not ended
var timer := 0.0
var bumps := 0
var race_length := 0.0
var _others := {}      # net player id -> car
var _toll_at := -1.0
var _fine_wait := 0.0
var tilt := Tilt.new()
var _tilt_warned := false
var _people_wait := 0.0
var _res := Resolution.new()
var _whistle := AudioStreamPlayer.new()

func _ready() -> void:
	_rng.randomize()
	get_tree().set_auto_accept_quit(true)
	get_tree().set_quit_on_go_back(false)
	Lang.english = Save.get_v("language") == "en"
	var loading := Loading.new()
	add_child(loading)
	# If the last start never finished, start again with the heavy effects off.
	var safe := FileAccess.file_exists(BOOT_MARK)
	if safe or Save.get_v("batterySaver"):
		Save.set_v("quality", "low")
		Save.set_v("batterySaver", false)
	Signs.bake(self)
	net.name = "Net"
	add_child(net)
	net.changed.connect(_on_net_changed)
	net.failed.connect(_on_net_failed)
	net.race_started.connect(func(id, dist): start_session("net", id, dist))
	FileAccess.open(BOOT_MARK, FileAccess.WRITE)
	await loading.step(0.05, Lang.t("আকাশ", "Sky"))
	_setup_sky()
	add_child(camera)
	camera.current = true
	camera.far = 900.0
	var city: String = Save.get_v("city")
	if not Data.CITIES.has(city):
		city = "dhaka"
	next_city = _choose_next(city)
	route = Route.new(city, next_city)
	world = World.new()
	add_child(world)
	world.setup(route)
	var first := int(floor(s / World.CHUNK))
	for k in 3:
		await loading.step(0.2 + k * 0.2, Lang.t("রাস্তা ও দোকান", "Roads and shops"))
		await world.build_now(first + k)
	await loading.step(0.8, Lang.t("গাড়ি", "Car"))
	ui = UI.new()
	add_child(ui)
	ui.hud.visible = false
	ui.action.connect(_on_action)
	events = Events.new(self)
	Ads.notice.connect(func(text: String): ui.toast(text, 3.0))
	Ads.resolved.connect(_on_ad)
	ui.map.main = self
	_level = Save.level()
	_setup_audio()
	_load_car(Save.get_v("car"))
	_apply_settings()
	await loading.step(0.95, Lang.t("প্রস্তুত", "Ready"))
	Report.load_last(Ads.plugin)
	_show_menu()
	if Report.text != "":
		Menus.report(self)
	add_child(_http)
	_http.request_completed.connect(_on_release)
	_http.request(LATEST, ["User-Agent: Carz", "Accept: application/vnd.github+json"])
	started = true
	loading.queue_free()
	for i in 30:
		await get_tree().process_frame
	DirAccess.remove_absolute(BOOT_MARK)
	print("Carz started in %d ms%s" % [Time.get_ticks_msec(), " (safe mode)" if safe else ""])
	if safe:
		ui.toast(Lang.t("গ্রাফিক্স লো করা হয়েছে", "Graphics were set to Low"), 4.0)

func _setup_sky() -> void:
	sky_mat.shader = load("res://scripts/sky.gdshader")
	var sky := Sky.new()
	sky.sky_material = sky_mat
	sky.radiance_size = Sky.RADIANCE_SIZE_128
	env.sky = sky
	env.background_mode = Environment.BG_SKY
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.reflected_light_source = Environment.REFLECTION_SOURCE_SKY
	env.tonemap_mode = Environment.TONE_MAPPER_ACES
	env.fog_enabled = true
	env.fog_mode = Environment.FOG_MODE_DEPTH
	env.fog_depth_begin = 90.0
	env.fog_depth_end = 540.0
	env.fog_sky_affect = 0.0
	var we := WorldEnvironment.new()
	we.environment = env
	add_child(we)
	add_child(sun)
	sun.directional_shadow_max_distance = 90.0
	sun.directional_shadow_mode = DirectionalLight3D.SHADOW_PARALLEL_2_SPLITS
	sun.shadow_bias = 0.04

func _apply_time() -> void:
	var time: String = Save.get_v("time")
	var night := time == "NIGHT"
	match time:
		"EVENING":
			sun.rotation_degrees = Vector3(-14, 55, 0)
			sun.light_color = Color(1.0, 0.62, 0.36)
			sun.light_energy = 1.25
			env.ambient_light_energy = 0.8
			env.fog_light_color = Color("d99a6c")
			_sky("41578f", "f0a060", "ffc9a0", 0.55)
		"NIGHT":
			sun.rotation_degrees = Vector3(-50, 30, 0)
			sun.light_color = Color(0.55, 0.65, 1.0)
			sun.light_energy = 0.22
			env.ambient_light_energy = 1.6
			env.fog_light_color = Color("20233a")
			_sky("050918", "2a2c48", "363a55", 0.3)
		_:
			sun.rotation_degrees = Vector3(-46, 48, 0)
			sun.light_color = Color(1.0, 0.94, 0.85)
			sun.light_energy = 1.35
			env.ambient_light_energy = 0.9
			env.fog_light_color = Color("b4c8de")
			_sky("2f6fc4", "b7d0ea", "ffffff", 0.5)
	var glow: StandardMaterial3D = world.mats["glow"]
	glow.emission_energy_multiplier = 3.0 if night else 0.5
	for m in ["facade_a", "facade_b", "facade_c", "glass"]:
		var mat: StandardMaterial3D = world.mats[m]
		mat.emission_enabled = night
		mat.emission = Color(1.0, 0.75, 0.45)
		mat.emission_operator = BaseMaterial3D.EMISSION_OP_MULTIPLY
		mat.emission_texture = mat.albedo_texture
		mat.emission_energy_multiplier = 0.55
	for l: SpotLight3D in lamps:
		l.visible = night

func _sky(top: String, horizon: String, cloud: String, cover: float) -> void:
	sky_mat.set_shader_parameter("top", Color(top))
	sky_mat.set_shader_parameter("horizon", Color(horizon))
	sky_mat.set_shader_parameter("cloud", Color(cloud))
	sky_mat.set_shader_parameter("cover", cover)

func _apply_settings() -> void:
	Engine.max_fps = Save.get_v("fps")
	Quality.apply(Save.get_v("quality"), get_viewport(), sun, env)
	_res.reset(Save.get_v("quality"), get_viewport(), Save.get_v("fps"))
	_apply_time()
	_play_track(false)

func track() -> int:
	return clampi(Save.get_v("track"), 0, Songs.count() - 1)

func _play_track(restart: bool) -> void:
	var index := track()
	var key := Songs.title(index)
	if restart or _music.get_meta("track", "") != key:
		_music.set_meta("track", key)
		_music.stream = Songs.stream(index)
		_music.stop()
	if not Save.get_v("music"):
		_music.stop()
	elif not _music.playing and _music.stream != null:
		_music.play()

func _next_track() -> void:
	Save.set_v("track", (track() + 1) % Songs.count())
	_play_track(true)
	ui.toast("♫ " + Songs.title(track()), 2.0)

func _setup_audio() -> void:
	add_child(_music)
	_music.volume_db = -9.0
	_music.finished.connect(_next_track)
	var tone := AudioStreamWAV.new()
	var bytes := PackedByteArray()
	bytes.resize(22050)
	for i in 11025:
		var time := i / 22050.0
		var warble := 2900.0 + 180.0 * sin(time * 190.0)
		bytes.encode_s16(i * 2, int(sin(TAU * warble * time) * 9000.0 * minf(1.0, (0.5 - time) * 20.0)))
	tone.format = AudioStreamWAV.FORMAT_16_BITS
	tone.mix_rate = 22050
	tone.data = bytes
	_whistle.stream = tone
	add_child(_whistle)
	var engine: AudioStreamOggVorbis = load("res://assets/audio/engine.ogg")
	engine.loop = true
	_engine.stream = engine
	add_child(_engine)
	for n in ["crash", "fanfare", "horn"]:
		var p := AudioStreamPlayer.new()
		p.stream = load("res://assets/audio/%s.ogg" % n)
		add_child(p)
		_sounds[n] = p

func _sound(n: String) -> void:
	if Save.get_v("effects"):
		_sounds[n].play()

func _load_car(id: String) -> void:
	if car_node != null:
		car_node.queue_free()
	spec = Data.car(id)
	car_node = Node3D.new()
	add_child(car_node)
	var paint: String = Save.get_v("paints").get(id, "")
	car = Vehicles.player_car(spec, paint)
	car_node.add_child(car.node)
	wheels_at = []
	for n in car.node.find_children("InteriorSteeringWheel*", "Node3D", true, false):
		wheels_at.append([n, n.basis])
	lamps = []
	for side in [-0.6, 0.6]:
		var l := SpotLight3D.new()
		l.position = Vector3(side, 0.7, 2.25)
		l.rotation_degrees = Vector3(-5, 180, 0)
		l.spot_range = 55.0
		l.spot_angle = 28.0
		l.light_energy = 7.0
		l.light_color = Color(1.0, 0.95, 0.85)
		l.visible = Save.get_v("time") == "NIGHT" or garage != null
		var beam: Array = Data.light(Save.get_v("lights").get(id, "std"))
		l.light_color = Color(beam[3])
		l.light_energy = beam[4]
		l.spot_range = beam[5]
		car_node.add_child(l)
		lamps.append(l)
	cabin = OmniLight3D.new()
	cabin.position = Vector3(0, 1.0, 0.45)
	cabin.omni_range = 1.6
	cabin.light_energy = 0.7
	cabin.visible = false
	car_node.add_child(cabin)
	_place_car()

func _choose_next(city: String) -> String:
	var options := Data.neighbours(city)
	var fresh := options.filter(func(o): return o[0] != previous_city)
	var unseen := fresh.filter(func(o): return not Save.get_v("visited").has(o[0]))
	var from: Array = unseen if not unseen.is_empty() else (fresh if not fresh.is_empty() else options)
	return from[_rng.randi() % from.size()][0]

# ---------------------------------------------------------------- menus

func paused_session() -> bool:
	return live and mode != "net"

func _show_menu() -> void:
	_leave_garage()
	_close_crash()
	_screen = "menu"
	driving = false
	ui.hud.visible = false
	_engine.stop()
	Menus.main_menu(self)

func _show_pause() -> void:
	ui.hud.visible = false
	driving = mode == "net" and live  # a shared race does not stop
	if not driving:
		_engine.stop()
	Menus.pause(self)

func _drive_on() -> void:
	_leave_garage()
	_close_crash()
	_screen = ""
	ui.close()
	ui.hud.visible = true
	driving = true
	live = true
	if Save.get_v("effects"):
		_engine.play()

## Loads a road and starts driving on it.
func start_session(new_mode: String, id: String, distance := 0.0, which := -1) -> void:
	if busy:
		return
	busy = true
	_close_crash()
	tilt.reset()
	_leave_garage()
	driving = false
	live = false
	ui.close()
	ui.hud.visible = false
	var loading := Loading.new()
	add_child(loading)
	await loading.step(0.1, Lang.t("রাস্তা তৈরি হচ্ছে", "Laying the road"))
	_end_race()
	for t in traffic:
		t.node.queue_free()
	traffic = []
	mode = new_mode
	route_id = id
	race_length = distance
	mission = which
	if id == "free":
		var city: String = Save.get_v("city")
		next_city = _choose_next(city)
		route = Route.new(city, next_city)
	else:
		route = Route.on_map(RealMap.get_route(id))
	world.reset(route)
	s = 60.0
	x = 2.2
	speed = 0.0
	yaw = 0.0
	steer = 0.0
	nitro = 1.0
	timer = 0.0
	bumps = 0
	_toll_at = -1.0
	var first := int(floor(s / World.CHUNK))
	for k in 3:
		await loading.step(0.3 + k * 0.2, Lang.t("রাস্তা ও দোকান", "Roads and shops"))
		await world.build_now(first + k)
	if distance > 0.0:
		race = Race.new()
		race.setup(self, s, distance, spec[2] * 0.74, _rng)
		if mode == "net" or (mode == "career" and Career.MISSIONS[which].type != "race"):
			race.clear()
	events.reset()
	_place_car()
	loading.queue_free()
	busy = false
	_drive_on()

func _start_mission(i: int) -> void:
	var m: Dictionary = Career.MISSIONS[i]
	start_session("career", m.route, float(m.get("dist", 0)), i)

func _end_race() -> void:
	if race != null:
		race.clear()
		race = null
	for id in _others:
		_others[id].queue_free()
	_others = {}
	ui.big_label.text = ""
	ui.place_label.text = ""

func _open_garage() -> void:
	garage_index = 0
	for i in Data.CARS.size():
		if Data.CARS[i][0] == Save.get_v("car"):
			garage_index = i
	garage = Garage.new()
	garage.position = Vector3(0, -400, 0)
	add_child(garage)
	_show_the_world(false)
	_load_car(Data.CARS[garage_index][0])
	Menus.garage(self)

func _leave_garage() -> void:
	if garage == null:
		return
	garage.queue_free()
	garage = null
	_show_the_world(true)
	_load_car(Save.get_v("car"))

func _show_the_world(on: bool) -> void:
	world.visible = on
	sun.visible = on
	for t in traffic:
		t.node.visible = on
	for r in (race.rivals if race != null else []):
		r.node.visible = on
	for l: SpotLight3D in lamps:
		l.visible = on and Save.get_v("time") == "NIGHT"

func _on_action(name: String) -> void:
	if busy:
		return
	var arg := name.get_slice(":", 1) if name.contains(":") else ""
	if name in ["single", "races", "career", "multi", "settings"]:
		_screen = ""
		Ads.cancel()
	match name.get_slice(":", 0):
		"copy_report":
			DisplayServer.clipboard_set(Report.text)
			ui.toast(Lang.t("কপি হয়েছে", "Copied"), 3.0)
		"go":
			# The road is the same for a while; only what lies ahead changes.
			next_city = arg
			var leg := route.leg_at(s)
			if s - leg.start < Route.CITY:
				route.replace_leg(next_city)
			else:
				ui.toast(Lang.t("হাইওয়েতে আছো — %s পৌঁছে তারপর বদলাতে পারবে", "On the highway — change it after %s") % Lang.city(leg.to))
				next_city = leg.to
			_show_pause()
		"play":
			start_session(arg, name.get_slice(":", 2), float(name.get_slice(":", 3)) if name.get_slice_count(":") > 3 else 0.0)
		"mission": _start_mission(int(arg))
		"restart":
			start_session(mode, route_id, race_length, mission)
		"resume": _drive_on()
		"pause": _show_pause()
		"menu":
			if mode == "net":
				net.close()
				live = false
				_end_race()
			_show_menu()
		"quit":
			Save.flush()
			get_tree().quit()
		"single": Menus.single(self)
		"races": Menus.races(self)
		"career": Menus.career(self)
		"multi": Menus.multi(self)
		"net_host":
			if not net.host():
				ui.toast(Lang.t("হোস্ট করা গেল না", "Could not host"))
			Menus.multi(self)
		"net_find":
			net.search()
			ui.toast(Lang.t("খুঁজছি…", "Looking…"), 2.0)
			Menus.multi(self)
		"net_join", "net_typed":
			var ip := arg if arg != "" else (ui.field.text.strip_edges() if ui.field != null else "")
			if ip.is_valid_ip_address():
				net.join(ip)
				ui.toast(Lang.t("যোগ দিচ্ছি…", "Joining…"), 3.0)
			else:
				ui.toast(Lang.t("সঠিক IP লেখো", "Type a valid IP"))
		"net_close":
			var was := net.active
			net.close()
			if was:
				Menus.multi(self)
			else:
				_show_menu()
		"netgo": net.start_race(arg, float(name.get_slice(":", 2)))
		"settings": Menus.settings(self)
		"graphics": Menus.graphics(self)
		"sound": Menus.sound(self)
		"credits": Menus.credits(self)
		"songs_add":
			Songs.pick(_on_songs)
		"songs_clear":
			Songs.remove_all()
			Save.set_v("track", 0)
			_play_track(true)
			Menus.sound(self)
		"garage": _open_garage()
		"ad_coins", "ad_continue":
			Ads.request(name.trim_prefix("ad_"))
			_refresh_ad_screen()
		"ad_privacy": Ads.plugin.showPrivacyOptions()
		"link": OS.shell_open(name.trim_prefix("link:"))
		"pay": events.pay()
		"refill", "tyres":
			var id: String = Data.CARS[garage_index][0]
			var kind: String = "fuel" if name == "refill" else "tyres"
			var cost: int = Data.refill_cost(Save.wear(kind, id)) if name == "refill" else Data.TYRES
			if Save.get_v("coins") >= cost:
				Save.set_v("coins", Save.get_v("coins") - cost)
				Save.set_wear(kind, id, 1.0)
				Save.flush()
				ui.toast(Lang.t("পেট্রোল ভরা হলো", "Tank filled") if name == "refill" else Lang.t("নতুন টায়ার লাগানো হলো", "New tyres on"), 2.0)
			Menus.garage(self)
		"lights":
			var id: String = Data.CARS[garage_index][0]
			var next: Array = Data.next_light(Save.get_v("lights").get(id, "std"))
			var bought: Dictionary = Save.get_v("lights_owned").duplicate(true)
			var mine: Array = bought.get(id, [])
			if next[0] != "std" and not mine.has(next[0]):
				if Save.get_v("coins") < next[2]:
					return
				Save.set_v("coins", Save.get_v("coins") - next[2])
				mine.append(next[0])
				bought[id] = mine
				Save.set_v("lights_owned", bought)
			var on: Dictionary = Save.get_v("lights").duplicate()
			on[id] = next[0]
			Save.set_v("lights", on)
			Save.flush()
			_load_car(id)
			Menus.garage(self)
		"car_next", "car_prev":
			garage_index = posmod(garage_index + (1 if name == "car_next" else -1), Data.CARS.size())
			_load_car(Data.CARS[garage_index][0])
			Menus.garage(self)
		"paint":
			var id: String = Data.CARS[garage_index][0]
			var paints: Dictionary = Save.get_v("paints").duplicate()
			paints[id] = Garage.PAINTS[(Garage.PAINTS.find(paints.get(id, "")) + 1) % Garage.PAINTS.size()]
			Save.set_v("paints", paints)
			Save.flush()
			_load_car(id)
		"buy":
			var c: Array = Data.CARS[garage_index]
			var owned: Array = Save.get_v("owned").duplicate()
			if not owned.has(c[0]):
				Save.set_v("coins", Save.get_v("coins") - c[9])
				owned.append(c[0])
				Save.set_v("owned", owned)
			Save.set_v("car", c[0])
			Save.flush()
			_load_car(c[0])
			Menus.garage(self)
		"garage_back": _show_menu()
		"camera":
			Save.set_v("camera", (Save.get_v("camera") + 1) % CAMERAS.size())
			ui.toast(Lang.t.callv(CAMERAS[Save.get_v("camera")]), 1.2)
		"song": _next_track()
		"language":
			Lang.english = not Lang.english
			Save.set_v("language", "en" if Lang.english else "bn")
			Save.flush()
			ui.relabel()
			Menus.settings(self)
		"horn": _sound("horn")
		"update": OS.shell_open(update_url)
		"check":
			ui.toast(Lang.t("খুঁজছি…", "Checking…"), 2.0)
			_http.cancel_request()
			_http.request(LATEST, ["User-Agent: Carz"])
		"set":
			match arg:
				"time": Save.set_v(arg, _cycle(TIMES.keys(), Save.get_v(arg)))
				"controls": Save.set_v(arg, _cycle(CONTROLS.keys(), Save.get_v(arg)))
				"quality": Save.set_v(arg, _cycle(Quality.ORDER, Save.get_v(arg)))
				"fps": Save.set_v(arg, _cycle(Quality.FPS, Save.get_v(arg)))
				"track": Save.set_v(arg, (track() + 1) % Songs.count())
				_: Save.set_v(arg, not Save.get_v(arg))
			_apply_settings()
			Save.flush()
			if arg in ["time", "quality", "fps", "showFps"]:
				Menus.graphics(self)
			elif arg in ["music", "track", "effects"]:
				Menus.sound(self)
			else:
				Menus.settings(self)

func _on_songs(added: int) -> void:
	if added > 0:
		Save.set_v("track", Songs.count() - added)
		Save.set_v("music", true)
		_play_track(true)
		ui.toast(Lang.t("%d টা গান যোগ হয়েছে", "%d songs added") % added)
	else:
		ui.toast(Lang.t("গান যোগ করা গেল না", "No songs could be added"))
	Menus.sound(self)

func _on_net_changed() -> void:
	if not live and not busy and garage == null and ui.panel != null:
		Menus.multi(self)
	elif mode == "net" and race != null and race.over:
		_net_result()

func _on_net_failed(_why: String) -> void:
	ui.toast(Lang.t("সংযোগ বিচ্ছিন্ন", "Connection lost"))
	if mode == "net" and live:
		live = false
		_end_race()
		_show_menu()

func _cycle(list: Array, value):
	return list[(list.find(value) + 1) % list.size()]

func _on_release(_result: int, code: int, _headers: PackedStringArray, body: PackedByteArray) -> void:
	var data = JSON.parse_string(body.get_string_from_utf8()) if code == 200 else null
	if not data is Dictionary:
		return
	var tag := str(data.get("tag_name", ""))
	var mine := str(ProjectSettings.get_setting("application/config/version", "0"))
	if not _newer(tag, mine):
		if ui.toast_label.text == Lang.t("খুঁজছি…", "Checking…"):
			ui.toast(Lang.t("তোমার গেম আপ টু ডেট", "Your game is up to date"))
		return
	for a in data.get("assets", []):
		var url := str(a.get("browser_download_url", ""))
		if url.ends_with(".apk") and url.contains("arm64-v8a") and url.begins_with("https://github.com/"):
			update_url = url
			update_version = tag
			ui.toast(Lang.t("নতুন আপডেট %s এসেছে — মেনু থেকে নামাও", "Update %s is out — get it from the menu") % tag, 5.0)
			if not live and not busy and garage == null:
				_show_menu()

func _newer(a: String, b: String) -> bool:
	var pa := a.split(".")
	var pb := b.split(".")
	for i in maxi(pa.size(), pb.size()):
		var va := int(pa[i]) if i < pa.size() else 0
		var vb := int(pb[i]) if i < pb.size() else 0
		if va != vb:
			return va > vb
	return false

func _notification(what: int) -> void:
	if not started or busy:
		return
	if what == NOTIFICATION_WM_GO_BACK_REQUEST:
		if driving:
			_show_pause()
		else:
			_show_menu()
	elif what == NOTIFICATION_APPLICATION_PAUSED and driving:
		_show_pause()

func _unhandled_input(event: InputEvent) -> void:
	if not started or busy:
		return
	if garage != null:
		if event is InputEventScreenDrag:
			garage.spin(event.relative.x * 0.008)
		elif event is InputEventMouseMotion and event.button_mask & MOUSE_BUTTON_MASK_LEFT and not DisplayServer.is_touchscreen_available():
			garage.spin(event.relative.x * 0.008)
	if event.is_action_pressed("ui_cancel"):
		_show_pause() if driving else _show_menu()
	elif event is InputEventKey and event.pressed and not event.echo and driving:
		if event.keycode == KEY_C:
			_on_action("camera")
		elif event.keycode == KEY_H:
			_on_action("horn")
	elif event is InputEventJoypadButton and event.pressed and driving:
		if event.button_index == JOY_BUTTON_Y:
			_on_action("camera")
		elif event.button_index == JOY_BUTTON_START:
			_show_pause()

# ---------------------------------------------------------------- driving

func _read_controls() -> Dictionary:
	var mode: String = Save.get_v("controls")
	var turn := 0.0
	var gas := ui.pressed("gas") or Input.is_key_pressed(KEY_UP) or Input.is_key_pressed(KEY_W)
	var brake := ui.pressed("brake") or Input.is_key_pressed(KEY_DOWN) or Input.is_key_pressed(KEY_S)
	var boost := ui.pressed("nitro") or Input.is_key_pressed(KEY_SHIFT) or Input.is_joy_button_pressed(0, JOY_BUTTON_A)
	if ui.pressed("left") or Input.is_key_pressed(KEY_LEFT) or Input.is_key_pressed(KEY_A):
		turn += 1.0
	if ui.pressed("right") or Input.is_key_pressed(KEY_RIGHT) or Input.is_key_pressed(KEY_D):
		turn -= 1.0
	if mode == "GYRO":
		turn = tilt.read(float(Save.get_v("tilt")), turn)
		if driving and not tilt.seen and timer > 3.0 and not _tilt_warned:
			_tilt_warned = true
			ui.toast(Lang.t("এই ফোনে টিল্ট সেন্সর থেকে সাড়া নেই — বাটন বেছে নাও", "No reading from the tilt sensor - choose Buttons"), 4.0)
	elif mode == "MOUSE" and Input.is_mouse_button_pressed(MOUSE_BUTTON_LEFT):
		var w := get_viewport().get_visible_rect().size.x
		turn = clampf((w * 0.5 - get_viewport().get_mouse_position().x) / (w * 0.25), -1.0, 1.0)
	var axis := Input.get_joy_axis(0, JOY_AXIS_LEFT_X)
	# Some phones list their own sensors as a joystick, so the stick only counts when chosen.
	if mode == "GAMEPAD" and absf(axis) > 0.15:
		turn = -axis
	gas = gas or Input.get_joy_axis(0, JOY_AXIS_TRIGGER_RIGHT) > 0.2
	brake = brake or Input.get_joy_axis(0, JOY_AXIS_TRIGGER_LEFT) > 0.2
	ui.pads.left.visible = mode == "BUTTONS"
	ui.pads.right.visible = mode == "BUTTONS"
	return {"turn": turn, "gas": gas or bool(Save.get_v("autoThrottle")), "brake": brake, "boost": boost}

var events: Events
var _care_wait := 0.0

func _drive(delta: float) -> void:
	var c := _read_controls()
	if race != null and race.count > 0.0:
		speed = 0.0
		c.gas = false
		c.boost = false
		c.turn = 0.0
	var racing := mode == "net" or (race != null and not race.rivals.is_empty())
	var boosting: bool = c.boost and nitro > 0.02 and not c.brake
	var top: float = spec[2] * 0.74 * (spec[6] if boosting else 1.0)
	var id: String = spec[0]
	var fuel := Save.wear("fuel", id)
	var tyres := Save.wear("tyres", id)
	if not racing:
		# A full tank lasts about twelve minutes of driving, a set of tyres about twenty five.
		if speed > 3.0:
			Save.set_wear("fuel", id, fuel - delta / (720.0 if not boosting else 360.0))
			Save.set_wear("tyres", id, tyres - delta / 1500.0)
		if fuel <= 0.0:
			boosting = false
			top = minf(top, 12.0)
		_care_wait -= delta
		if _care_wait <= 0.0 and (fuel < 0.15 or tyres < 0.2):
			_care_wait = 45.0
			ui.toast(Lang.t("তেল কম! গ্যারেজে গিয়ে পেট্রোল ভরো", "Low fuel! Refill in the garage") if fuel < 0.15 else Lang.t("টায়ার ক্ষয়ে গেছে! গ্যারেজে বদলাও", "Worn tyres! Change them in the garage"), 4.0)
	var off_road := absf(x) > 8.2
	if off_road:
		top = minf(top, 30.0 + spec[5])
	if route.city_at(s) != "" and not boosting and not racing:
		top = minf(top, 38.0)
	var toll := world.post_near(s + 14.0, "tolls", 28.0)
	if not toll.is_empty() and not racing:
		top = minf(top, 12.0)
		if _toll_at != toll[0]:
			_toll_at = toll[0]
			ui.toast(toll[1], 4.0)
	_fine_wait -= delta
	if _fine_wait <= 0.0 and not racing and speed * 3.6 > 142.0 and not world.post_near(s + 10.0, "police", 14.0).is_empty():
		_fine_wait = 20.0
		Save.set_v("coins", maxi(Save.get_v("coins") - 1, 0))
		if Save.get_v("effects"):
			_whistle.play()
		ui.toast(Lang.t("ট্রাফিক পুলিশ: আস্তে চালাও! −১ কয়েন", "Traffic police: slow down! −1 coin"), 3.5)
	if c.brake:
		speed = move_toward(speed, 0.0, spec[4] * 0.8 * delta)
	elif c.gas or boosting:
		var pull: float = spec[3] * 0.55 * (2.0 if boosting else 1.0) * (1.0 - 0.6 * clampf(speed / top, 0.0, 1.0))
		speed = move_toward(speed, top, (pull if speed < top else 22.0) * delta)
	else:
		speed = move_toward(speed, 0.0, 5.0 * delta)
	nitro = clampf(nitro + (-0.28 if boosting else 0.05) * delta, 0.0, 1.0)
	# A car standing still does not turn, however the phone is held.
	var rolling := clampf(speed / 6.0, 0.0, 1.0)
	steer = move_toward(steer, c.turn * rolling, 4.5 * delta)
	var reach: float = lerpf(0.34, 0.15, clampf(speed / 60.0, 0.0, 1.0)) * (spec[5] / 12.0)
	if not racing and tyres < 0.2:
		reach *= 0.75
	yaw = lerpf(yaw, steer * reach, 1.0 - exp(-7.0 * delta * rolling))
	s += speed * cos(yaw) * delta
	x += speed * sin(yaw) * delta * minf(1.0, speed / 4.0 + 0.2)
	var limit := 11.3 if route.city_at(s) != "" else 30.0
	if not route.real.is_empty():
		var kind := route.kind_at(s)
		if kind in ["ramp", "elevated", "bridge"]:
			limit = 7.0
		elif kind == "airport":
			limit = 11.3
	if absf(x) > limit:
		x = clampf(x, -limit, limit)
		speed = move_toward(speed, 8.0, 30.0 * delta)
	_crash_wait -= delta
	for o in world.solids_near(s):
		if s + 2.1 > o[0] and s - 2.1 < o[1] and x + 0.95 > o[2] and x - 0.95 < o[3]:
			var centre: float = (o[2] + o[3]) * 0.5
			var wide: float = o[3] - o[2]
			if wide > 2.0:
				# a long edge: slide along it
				x = o[2] - 0.96 if x < centre else o[3] + 0.96
				speed = move_toward(speed, 10.0, 25.0 * delta)
			else:
				var edge: float = o[2] - 0.98 if x < centre else o[3] + 0.98
				x = edge
				if absf(o[3] - o[2]) < 1.0 and o[1] - o[0] > 20.0:
					speed = move_toward(speed, 12.0, 25.0 * delta)
				else:
					_bump(0.55)
			break
	if route.real.is_empty():
		_trip()
	_progress(delta)
	_second += delta
	if speed > 3.0:
		Save.set_v("driving", float(Save.get_v("driving")) + delta)
		if _second >= 60.0:
			_second -= 60.0
			Save.set_v("coins", Save.get_v("coins") + 1)
			ui.toast(Lang.t("+১ কয়েন", "+1 coin"), 2.0)
			Save.flush()
	else:
		_second = minf(_second, 59.0)
	var level := Save.level()
	if level > _level:
		_level = level
		Save.set_v("unlocked", level)
		Save.flush()
		_sound("fanfare")
		ui.toast(Lang.t("লেভেল %d আনলক!", "Level %d unlocked!") % level, 3.5)
	_engine.pitch_scale = 0.7 + fposmod(speed, 16.0) / 16.0 * 0.7 + speed / 55.0
	_engine.volume_db = -13.0 + (4.0 if boosting else 0.0)

## Countdown, race positions and the end of a route.
func _progress(delta: float) -> void:
	if race == null or race.count <= 0.0:
		timer += delta
	if race != null:
		if race.over:
			return
		race.update(delta, s, route, traffic)
		ui.big_label.text = str(int(race.count) + 1) if race.count > 0.0 else ("GO!" if race.time < 1.0 else "")
		if s + 500.0 > race.finish:
			race.show_gate(self, route)
		if s >= race.finish:
			_finish_race()
		return
	if not route.real.is_empty() and s >= route.real.length - 60.0:
		_finish_trip()

func _finish_race() -> void:
	race.over = true
	live = false
	_sound("fanfare")
	if mode == "net":
		race.done_order.append("you")
		net.finished(race.time)
		_net_result()
		return
	race.done_order.append("you")
	var place := race.place(s)
	var coins := 0
	var note := ""
	if mode == "career":
		var m: Dictionary = Career.MISSIONS[mission]
		if place <= m.place:
			coins = _pass_mission()
			note = Lang.t("মিশন সফল!", "Mission complete!")
		else:
			note = Lang.t("হলো না — আবার চেষ্টা করো", "Not this time — try again")
	else:
		coins = [8, 5, 3, 1][mini(place, 4) - 1]
		Save.set_v("coins", Save.get_v("coins") + coins)
	Save.flush()
	_end_drive(Lang.t("তুমি %d নম্বর", "You finished %d") % place, "%s\n%s %.1f s  •  +%d %s" % [note, Lang.t("সময়", "Time"), race.time, coins, Lang.t("কয়েন", "coins")])

func _finish_trip() -> void:
	live = false
	_sound("fanfare")
	var coins := maxi(2, int(route.real.length / 2000.0))
	var note := ""
	if mode == "career":
		var m: Dictionary = Career.MISSIONS[mission]
		if timer <= m.get("limit", INF) and bumps <= m.get("bumps", 1000):
			coins = _pass_mission()
			note = Lang.t("মিশন সফল!", "Mission complete!")
		else:
			coins = 0
			note = Lang.t("হলো না — আবার চেষ্টা করো", "Not this time — try again")
	else:
		Save.set_v("coins", Save.get_v("coins") + coins)
	Save.set_v("arrivals", Save.get_v("arrivals") + 1)
	Save.flush()
	_end_drive(Lang.t("পৌঁছে গেছো!", "You have arrived!"), "%s\n%s\n%d:%02d  •  %d %s  •  +%d %s" % [note, RealMap.title(route_id), int(timer) / 60, int(timer) % 60, bumps, Lang.t("ধাক্কা", "bumps"), coins, Lang.t("কয়েন", "coins")])

## Pays a mission once; playing it again earns nothing more.
func _pass_mission() -> int:
	if Save.get_v("career") != mission:
		return 0
	var reward: int = Career.MISSIONS[mission].reward
	Save.set_v("career", mission + 1)
	Save.set_v("coins", Save.get_v("coins") + reward)
	return reward

func _end_drive(title: String, note: String) -> void:
	driving = false
	ui.hud.visible = false
	ui.big_label.text = ""
	_engine.stop()
	Menus.result(self, title, note.strip_edges())

func _net_result() -> void:
	var rows: Array = net.players.values()
	rows.sort_custom(func(a, b): return (a.time if a.time >= 0.0 else INF) < (b.time if b.time >= 0.0 else INF))
	var lines := []
	for i in rows.size():
		var p: Dictionary = rows[i]
		var me: bool = net.players.get(multiplayer.get_unique_id()) == p
		lines.append("%d. %s  %s" % [i + 1, Lang.t("তুমি", "You") if me else p.name, "%.1f s" % p.time if p.time >= 0.0 else "…"])
	ui.hud.visible = false
	_engine.stop()
	Menus.result(self, Lang.t("রেসের ফল", "Race result"), "\n".join(lines))

## The friends' cars, eased towards where they last said they were.
func _remote_cars(delta: float) -> void:
	net.report(delta, s, x, yaw, speed)
	var me := multiplayer.get_unique_id()
	var ahead := 0
	var i := 0
	for id in net.players:
		if id == me:
			continue
		var p: Dictionary = net.players[id]
		if not _others.has(id):
			var node := Node3D.new()
			node.add_child(Vehicles.sports_car(Color(Race.PAINTS[i % 3]), Color("151515")).node)
			add_child(node)
			node.set_meta("s", p.s)
			_others[id] = node
		var other: Node3D = _others[id]
		var at: float = lerpf(other.get_meta("s") + p.v * delta, p.s, 1.0 - exp(-6.0 * delta))
		other.set_meta("s", at)
		other.transform = route.frame(at, p.x)
		other.rotate_y(p.yaw)
		if p.time >= 0.0 or p.s > s:
			ahead += 1
		i += 1
	for id in _others.keys():
		if not net.players.has(id):
			_others[id].queue_free()
			_others.erase(id)
	if race != null and not race.over:
		ui.place_label.text = "%d / %d" % [ahead + 1, net.players.size()]

## Which card with an ad button is open: "menu", "garage", "crash" or none.
var _screen := ""
var crashed := false
var _crash_pending := false

func _close_crash() -> void:
	crashed = false
	_crash_pending = false
	Ads.cancel()

## Redraws the card that holds the ad button, so it shows loading or ready.
func _refresh_ad_screen() -> void:
	if crashed:
		Menus.crash(self)
	elif garage != null:
		Menus.garage(self)
	elif _screen == "menu":
		Menus.main_menu(self)

func _on_ad(purpose: String, earned: bool) -> void:
	if purpose == "continue" and earned and crashed:
		_continue_drive()
	else:
		_refresh_ad_screen()

## The drive stops at the crash until the player chooses.
func _show_crash() -> void:
	crashed = true
	driving = false
	live = false  # so that no other menu can resume it
	_screen = "crash"
	ui.hud.visible = false
	_engine.stop()
	Menus.crash(self)

## Back on the road where the crash happened, with the way ahead cleared.
func _continue_drive() -> void:
	for i in range(traffic.size() - 1, -1, -1):
		if absf(traffic[i].s - s) < 30.0:
			traffic[i].node.queue_free()
			traffic.remove_at(i)
	x = 2.2
	speed = 0.0
	yaw = 0.0
	steer = 0.0
	_crash_wait = 3.0
	_drive_on()

func _bump(keep: float) -> void:
	if _crash_wait <= 0.0:
		bumps += 1
		# A touch at walking pace is not a crash, and a shared race cannot stop for one player.
		if driving and mode != "net" and speed > 4.0:
			_crash_pending = true
		speed *= keep
		shake = 0.3
		_crash_wait = 0.6
		_sound("crash")

func _trip() -> void:
	var leg := route.leg_at(s)
	if s < leg.end - 2.0 or route.legs.back() != leg:
		return
	previous_city = leg.from
	var here: String = leg.to
	Save.set_v("city", here)
	Save.set_v("arrivals", Save.get_v("arrivals") + 1)
	var visited: Array = Save.get_v("visited").duplicate()
	if not visited.has(here):
		visited.append(here)
		Save.set_v("visited", visited)
	Save.flush()
	next_city = _choose_next(here)
	route.add_leg(here, next_city)
	_sound("fanfare")
	ui.toast(Lang.t("স্বাগতম %s!\nপরের গন্তব্য %s", "Welcome to %s!\nNext: %s") % [Lang.city(here), Lang.city(next_city)], 5.0)

func _traffic(delta: float) -> void:
	var city := route.city_at(s) != ""
	for i in range(traffic.size() - 1, -1, -1):
		var t: Dictionary = traffic[i]
		if t.s < s - 60.0 or t.s > s + 520.0:
			t.node.queue_free()
			traffic.remove_at(i)
	var kind_here := "" if route.real.is_empty() else route.kind_at(s)
	var fast_road := kind_here in ["ramp", "elevated", "bridge", "highway"]
	var racing := mode == "net" or (race != null and not race.rivals.is_empty())
	var want: int = int(Quality.now.traffic) if city else int(Quality.now.traffic * 0.7)
	if racing:
		want = 0 if mode == "net" else 6
	var tries := 0
	while traffic.size() < want and tries < 8:
		tries += 1
		var dir := 1.0 if racing or _rng.randf() < 0.5 else -1.0
		var lane: float = [2.1, 5.8][_rng.randi() % 2] * dir
		var at := s + _rng.randf_range(70.0, 500.0) if driving or traffic.size() > 6 else s + _rng.randf_range(14.0, 160.0)
		var free := true
		for o in traffic:
			if absf(o.s - at) < 18.0 and absf(o.x - lane) < 2.0:
				free = false
		if not free:
			continue
		var kinds: Array = Vehicles.KINDS if city and not fast_road else ["sedan", "sedan", "bus", "bus", "truck", "truck", "cng", "bike"]
		var kind: String = kinds[_rng.randi() % kinds.size()]
		if fast_road and kind in ["cng", "bike"]:
			kind = "sedan"
		if kind == "rickshaw":
			lane = 6.6 * dir
		var v: Dictionary = Vehicles.traffic(kind, _rng.randi())
		add_child(v.node)
		var pace: float = {"sedan": 19.0, "bus": 17.0, "truck": 13.0, "cng": 10.0, "bike": 16.0, "rickshaw": 3.0}[kind]
		traffic.append({"node": v.node, "s": at, "x": lane, "v": pace * (0.6 if city else 1.0) * _rng.randf_range(0.85, 1.15), "dir": dir, "len": v.length, "wide": v.width, "now": 0.0})
	for t in traffic:
		var goal: float = t.v
		for o in traffic:
			if o != t and o.dir == t.dir and absf(o.x - t.x) < 1.6:
				var gap: float = (o.s - t.s) * t.dir
				if gap > 0.0 and gap < t.len + 7.0:
					goal = minf(goal, o.now)
		var mine: float = (s - t.s) * t.dir
		if t.dir > 0.0 and absf(x - t.x) < 1.8 and mine > 0.0 and mine < t.len + 6.0:
			goal = minf(goal, speed)
		if events.blocking():
			var short: float = (events.at - t.s) * t.dir
			if short > 0.0 and short < t.len + 9.0:
				goal = 0.0
		t.now = move_toward(t.now, goal, (40.0 if goal == 0.0 else 9.0) * delta) if driving else 0.0
		t.s += t.now * t.dir * delta
		t.node.transform = route.frame(t.s, t.x)
		if t.dir < 0.0:
			t.node.rotate_y(PI)
		if driving and absf(t.s - s) < (t.len + 4.3) * 0.5 and absf(t.x - x) < (t.wide + 1.95) * 0.5:
			x = clampf(t.x + (1.0 if x > t.x else -1.0) * (t.wide + 2.0) * 0.5, -11.0, 11.0)
			_bump(0.4)

func _place_car() -> void:
	car_node.transform = route.frame(s, x)
	car_node.rotate_y(yaw)

func _animate(delta: float) -> void:
	_place_car()
	var roll := speed * delta / 0.39
	for w: Node3D in car.wheels:
		w.rotate_x(fposmod(roll, TAU) if roll < 0.9 else 0.9)
	for w: Node3D in car.front:
		w.rotation.y = steer * 0.35
	for pair in wheels_at:
		pair[0].basis = Basis(Vector3(0, -0.25, 1).normalized(), -steer * 1.3) * pair[1]
	car.tail.emission_energy_multiplier = 3.0 if driving and (ui.pressed("brake") or Input.is_key_pressed(KEY_DOWN)) else 0.4

func _camera(delta: float) -> void:
	shake = maxf(0.0, shake - delta)
	var jolt := Vector3(randf() - 0.5, randf() - 0.5, 0) * shake * 0.3
	var mode: int = Save.get_v("camera") if driving else -1
	var t := car_node.transform
	camera.near = 0.3
	cabin.visible = mode == 1
	for part: Node3D in car.roof:
		part.visible = mode != 1
	if mode < 0:
		menu_angle += delta * 0.18
		var eye := t * Vector3(sin(menu_angle + 0.7) * 6.0, 1.7, cos(menu_angle + 0.7) * 6.0)
		# The menu card sits on the left, so the car is framed right of centre.
		camera.fov = 48.0
		camera.look_at_from_position(eye, t.origin + Vector3(0, 0.6, 0))
		camera.h_offset = -1.3
		return
	camera.h_offset = 0.0
	var fast := clampf(speed / 65.0, 0.0, 1.0)
	match mode:
		1:
			camera.near = 0.05
			camera.fov = 70.0
			var eye: Vector3 = car.get("eye", Vector3(0, 1.1, 0.12))
			camera.look_at_from_position(t * (eye + jolt * 0.2), t * Vector3(0, eye.y - 0.55, eye.z + 3.9))
		2:
			camera.fov = 72.0 + fast * 8.0
			camera.look_at_from_position(t * (Vector3(0, 1.25, 1.2) + jolt), t * Vector3(0, 0.8, 12.0))
		_:
			var back := 6.0 if mode == 0 else 10.5
			var high := 2.1 if mode == 0 else 3.8
			var frame := route.frame(s - back, x * 0.96)
			camera.fov = 62.0 + fast * 13.0
			camera.look_at_from_position(frame.origin + Vector3(0, high, 0) + jolt, route.at(s + 7.0, x * 0.92, 0.7))

var _note_wait := 0.0

func _process(delta: float) -> void:
	if not started or busy:
		return
	_note_wait -= delta
	if _note_wait <= 0.0:
		_note_wait = 3.0
		Report.note(self)
	delta = minf(delta, 0.05)
	if garage != null:
		garage.update(delta, car_node, camera)
		return
	if live and not driving:
		return  # paused: nothing moves
	if driving:
		_drive(delta)
	else:
		speed = 0.0
		steer = 0.0
		yaw = 0.0
	world.update(s, delta, 1)
	_res.update(delta, get_viewport(), driving)
	_people_wait -= delta
	if _people_wait <= 0.0:
		_people_wait = 0.25
		People.tick(get_tree(), camera)
	_traffic(delta)
	events.update(delta, mode == "single" and race == null)
	_animate(delta)
	if mode == "net" and live or mode == "net" and net.connected and race != null:
		_remote_cars(delta)
	var here := route.at(s)
	if Vector2(here.x, here.z).length() > 1500.0 and not world.building:
		world.rebase(Vector2(here.x, here.z))
		_place_car()
	_camera(delta)
	if _crash_pending:
		_crash_pending = false
		if driving and live:
			_show_crash()
	if ui.hud.visible:
		var leg := route.leg_at(s)
		ui.speed_label.text = "%d km/h" % int(speed * 3.6)
		ui.nitro_bar.value = nitro
		var part: float = clampf((s - leg.start) / (leg.end - leg.start), 0.0, 1.0)
		var km := int(ceil((1.0 - part) * Data.road_km(leg.from, leg.to)))
		ui.trip_label.text = Lang.t("%s → %s   %s কিমি", "%s → %s   %s km") % [Lang.city(leg.from), Lang.city(leg.to), Lang.number(km)]
		if race != null:
			part = clampf((s - race.start) / (race.finish - race.start), 0.0, 1.0)
			ui.trip_label.text = "%.0f m   •   %.1f s" % [maxf(race.finish - s, 0.0), race.time]
			if not race.rivals.is_empty():
				ui.place_label.text = "%d / 4" % race.place(s)
		elif not route.real.is_empty():
			part = clampf(s / (route.real.length - 60.0), 0.0, 1.0)
			ui.trip_label.text = "%.1f %s" % [maxf(route.real.length - 60.0 - s, 0.0) / 1000.0, Lang.t("কিমি বাকি", "km to go")]
			if mode == "career":
				var limit: float = Career.MISSIONS[mission].get("limit", 0.0)
				ui.place_label.text = "%d s" % int(limit - timer) if limit > 0.0 else ""
		ui.fps_label.text = "FPS %d" % Engine.get_frames_per_second() if Save.get_v("showFps") else ""
		ui.trip_bar.value = part
		ui.info_label.text = Lang.t("লেভেল %d\nকয়েন %d", "Level %d\nCoins %d") % [Save.level(), Save.get_v("coins")]
		ui.info_label.text += Lang.t("  •  তেল %d%%", "  •  Fuel %d%%") % roundi(Save.wear("fuel", spec[0]) * 100.0)
