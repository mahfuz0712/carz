class_name Events
extends RefCounted
## Things that happen on the road ahead: a police check post, a hartal, a shakedown.

const ORDER := ["checkpost", "hartal", "checkpost", "chanda"]
const SLOGAN := "গাছ লাগাও, পরিবেশ বাঁচাও"

var main: Node
var current := ""
var at := 0.0
var node: Node3D = null
var next_at := 0.0
var _turn := 0
var _wait := 0.0
var _done := false
var _people: Array = []  # {node, x, aside}

func _init(owner: Node) -> void:
	main = owner

## Called when a road is loaded: the first one comes soon.
func reset() -> void:
	clear()
	_turn = 0
	next_at = main.s + 380.0

func clear() -> void:
	if node != null:
		node.queue_free()
	node = null
	current = ""
	_people = []
	if main.ui != null:
		main.ui.pads.pay.visible = false

## Whether people on the road are stopping every car just now.
func blocking() -> bool:
	return current in ["hartal", "chanda"] and not _done

func spawn(kind: String, where: float) -> void:
	clear()
	current = kind
	at = where
	_done = false
	_wait = 0.0
	node = Node3D.new()
	main.add_child(node)
	var mb := MB.new()
	match kind:
		"checkpost":
			for side in [-1.0, 1.0]:
				for k in 3:
					var p := Vector3(side * (7.4 - k * 0.2), 0, -k * 3.0)
					mb.box("paint", Transform3D.IDENTITY, p + Vector3(0, 0.75, 0), Vector3(1.6, 0.35, 0.15), Color("f4f4f4"))
					for j in 3:
						mb.box("paint", Transform3D.IDENTITY, p + Vector3(-0.5 + j * 0.5, 0.75, -0.08), Vector3(0.22, 0.35, 0.02), Color("d32f2f"))
					for x in [-0.7, 0.7]:
						mb.box("metal", Transform3D.IDENTITY, p + Vector3(x, 0.35, 0), Vector3(0.08, 0.7, 0.08), Color("55585c"))
				for k in 4:
					mb.cylinder("paint", Transform3D.IDENTITY, Vector3(side * 5.0 * (1.0 if side > 0 else 1.5), 0, -12.0 + k * 2.5), 0.2, 0.6, Color("ff6d00"), 10, 0.04)
				_person(0, Vector3(side * 6.4, 0, -1.5), PI)
				_person(2, Vector3(side * 8.6, 0, 2.0), PI)
			# the board over the road
			for x in [-8.8, 8.8]:
				mb.box("metal", Transform3D.IDENTITY, Vector3(x, 2.6, 0), Vector3(0.18, 5.2, 0.18), Color("6a6f75"))
			mb.box("paint", Transform3D.IDENTITY, Vector3(0, 5.2, 0), Vector3(17.8, 0.9, 0.12), Color("1a3f7a"), 2.0, true)
			_text("পুলিশ চেক পোস্ট — থামুন", Vector3(0, 5.2, -0.12), 0.75, Color.WHITE)
		"hartal":
			for i in 11:
				var x := -7.0 + i * 1.4
				_person(i, Vector3(x, 0, (i % 2) * 0.9), PI, (8.9 + (i % 3) * 0.6) * signf(x + 0.1))
			for x in [-4.2, 3.5]:
				for dx in [-1.9, 1.9]:
					mb.box("plain", Transform3D.IDENTITY, Vector3(x + dx, 1.4, -0.5), Vector3(0.07, 2.8, 0.07), Color("8a6a43"))
				mb.box("paint", Transform3D.IDENTITY, Vector3(x, 2.45, -0.5), Vector3(4.0, 0.8, 0.05), Color("1d6b34"), 2.0, true)
				_text(SLOGAN, Vector3(x, 2.45, -0.56), 0.36, Color.WHITE)
			_text("হরতাল", Vector3(0, 3.35, -0.5), 0.6, Color("ff5a4a"))
		"chanda":
			for i in 4:
				var x: float = [0.6, 2.4, 4.0, -2.0][i]
				_person(0 if i % 2 == 0 else 2, Vector3(x, 0, (i % 2) * 0.7), PI, (9.0 + i * 0.4) * signf(x))
			mb.beam("plain", Vector3(-7.5, 0.9, -0.6), Vector3(7.5, 0.75, -0.6), 0.14, Color("8a6a43"))
	if not mb.surfaces.is_empty():
		var mi := MeshInstance3D.new()
		mi.mesh = mb.mesh(Vehicles._mats())
		mi.visibility_range_end = 400.0
		node.add_child(mi)
	node.transform = main.route.frame(at)

func _person(model: int, pos: Vector3, facing: float, aside := 0.0) -> void:
	var p := People.make(model, false, 160.0)
	p.position = pos
	p.rotation.y = facing
	node.add_child(p)
	_people.append({"node": p, "x": pos.x, "aside": aside if aside != 0.0 else pos.x})

func _text(text: String, pos: Vector3, height: float, col: Color) -> void:
	var back := Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO)
	Scenery.label(node, back, Vector3(-pos.x, pos.y, -pos.z), text, height, col, 200.0, 3.8 if height < 0.5 else 0.0)

func update(delta: float, allowed: bool) -> void:
	if not allowed:
		if current != "":
			clear()
		return
	var s: float = main.s
	if current == "":
		if s + 320.0 >= next_at:
			var where := maxf(next_at, s + 200.0)
			var kind: String = ORDER[_turn % ORDER.size()]
			var road: String = "" if main.route.real.is_empty() else main.route.kind_at(where)
			if road in ["ramp", "elevated", "bridge"]:
				next_at = where + 300.0
				return
			_turn += 1
			spawn(kind, where)
		return
	node.transform = main.route.frame(at)
	if _done:
		for p in _people:
			p.node.position.x = move_toward(p.node.position.x, p.aside, 4.0 * delta)
	var gap: float = at - s
	if gap < -60.0:
		next_at = at + main._rng.randf_range(550.0, 900.0)
		clear()
		return
	if _done or not main.driving:
		return
	match current:
		"checkpost":
			if gap < 22.0 and gap > -4.0 and main.speed < 1.0:
				_wait += delta
				main.ui.toast("পুলিশ: কাগজপত্র দেখি…" if _wait < 2.5 else "পুলিশ: ঠিক আছে, যান।", 1.0)
				if _wait >= 2.5:
					_done = true
			elif gap <= -4.0:
				_done = true
				_fine(2)
				main.ui.toast(Lang.t("চেক পোস্টে থামোনি! −২ কয়েন", "You ran the check post! −2 coins"), 4.0)
		"hartal":
			if gap < 60.0:
				main.ui.toast("✊ %s! %s!" % [SLOGAN, SLOGAN], 1.0)
			_hold(gap)
			if gap < 14.0 and main.speed < 1.0:
				_wait += delta
				if _wait >= 7.0:
					_open(Lang.t("হরতালকারীরা রাস্তা ছেড়ে দিল", "The protesters let you through"))
		"chanda":
			_hold(gap)
			var here: bool = gap < 14.0 and main.speed < 1.0
			var pay: Button = main.ui.pads.pay
			pay.visible = here
			if here:
				_wait += delta
				pay.text = Lang.t("২ কয়েন দাও", "Pay 2 coins")
				pay.disabled = Save.get_v("coins") < 2
				main.ui.toast(Lang.t("চাঁদাবাজ: ভাই, চা-নাস্তার টাকা দেন!\nনা দিলে অপেক্ষা করো — পুলিশ আসছে %d", "\"Pay up!\" Or wait — police in %d") % ceili(9.0 - _wait), 1.0)
				if _wait >= 9.0:
					if Save.get_v("effects"):
						main._whistle.play()
					_open(Lang.t("পুলিশের বাঁশি শুনে চাঁদাবাজরা পালাল!", "The police whistle! They ran."))

func pay() -> void:
	if current == "chanda" and not _done and Save.get_v("coins") >= 2:
		_fine(2)
		_open(Lang.t("−২ কয়েন। রাস্তা খোলা।", "−2 coins. The road is open."))

## Nobody drives through a line of people.
func _hold(gap: float) -> void:
	if gap < 5.0 and gap > -1.0:
		main.s = at - 5.0
		main.speed = 0.0

func _open(note: String) -> void:
	_done = true
	main.ui.pads.pay.visible = false
	main.ui.toast(note, 3.5)

func _fine(coins: int) -> void:
	Save.set_v("coins", maxi(Save.get_v("coins") - coins, 0))
	Save.flush()
	if Save.get_v("effects"):
		main._whistle.play()
