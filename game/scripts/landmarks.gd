class_name Landmarks
## Named places: universities, the hotel, the airport, toll plazas, road signs and traffic police.

## How much road (metres) each building takes up on its side.
const SPAN := {"brac": 50.0, "iub": 56.0, "nub": 40.0, "green": 60.0, "meridien": 42.0, "airport": 150.0}

static func _name(node: Node3D, t: Transform3D, pos: Vector3, text: String, height: float, width: float, col := Color.WHITE) -> void:
	Scenery.label(node, t, pos, text, height, col, 420.0, width)

static func _windows(mb: MB, t: Transform3D, w: float, y0: float, floors: int, z: float, frame: Color, mat := "glass") -> void:
	for f in floors:
		var y := y0 + f * 3.2
		Scenery.panel(mb, mat, t, -w * 0.5, w * 0.5, y + 0.6, y + 3.0, z, Color.WHITE, Rect2(0, 0, w / 4.0, 0.6))
		mb.box("plaster", t, Vector3(0, y + 3.1, z + 0.05), Vector3(w + 0.2, 0.3, 0.3), frame)
	for k in int(w / 4.0) + 1:
		mb.box("plaster", t, Vector3(-w * 0.5 + k * w / int(w / 4.0), y0 + floors * 1.6, z + 0.12), Vector3(0.18, floors * 3.2, 0.2), frame)

static func _block(mb: MB, t: Transform3D, w: float, h: float, d: float, col: Color, mat := "plaster", z := 0.0) -> void:
	mb.box(mat, t, Vector3(0, h * 0.5, z - d * 0.5), Vector3(w, h, d), col, 3.0)

static func _gate(mb: MB, node: Node3D, t: Transform3D, w: float, name: String, col: Color) -> void:
	for x in [-w * 0.5, w * 0.5]:
		mb.box("plaster", t, Vector3(x, 2.0, 3.0), Vector3(0.9, 4.0, 0.9), col)
	mb.box("gloss", t, Vector3(0, 4.5, 3.0), Vector3(w + 1.2, 1.3, 0.5), col, 2.0, true)
	_name(node, t, Vector3(0, 4.5, 3.28), name, 0.75, w)

## Builds a landmark at frame t (local +Z looks at the road).
static func build(kind: String, node: Node3D, mb: MB, t: Transform3D, name: String, rng: RandomNumberGenerator) -> void:
	match kind:
		"brac":
			# stepped tower wrapped in green planters and slim fins
			_block(mb, t, 40.0, 4.5, 16.0, Color("4a4d52"), "concrete", -4.0)
			for f in 12:
				var y := 4.5 + f * 3.2
				var w := 40.0 - (f / 4) * 4.0
				Scenery.panel(mb, "glass", t, -w * 0.5, w * 0.5, y, y + 2.6, -4.0, Color.WHITE, Rect2(0, 0, w / 4.0, 0.6))
				mb.box("concrete", t, Vector3(0, y + 2.9, -11.0), Vector3(w + 0.8, 0.45, 15.0), Color("e7e4dc"), 3.0, true)
				for k in 14:
					Scenery.bush(mb, t * Vector3(-w * 0.5 + (k + 0.5) * w / 14.0, y + 3.0, -3.7), 0.55, rng)
				for k in int(w / 2.2):
					mb.box("metal", t, Vector3(-w * 0.5 + 0.6 + k * 2.2, y + 1.3, -3.7), Vector3(0.1, 2.6, 0.45), Color("9aa0a4"))
			_gate(mb, node, t, 18.0, name, Color("1b3f6b"))
			_name(node, t, Vector3(0, 41.5, -3.4), "BRAC UNIVERSITY", 2.4, 30.0)
		"iub":
			# wide red-brick campus with a tall arched entrance
			for side in [-17.0, 17.0]:
				var w := t * Transform3D(Basis.IDENTITY, Vector3(side, 0, 0))
				_block(mb, w, 17.0, 24.0, 14.0, Color.WHITE, "brick", -2.0)
				_windows(mb, w, 15.0, 1.0, 7, -1.9, Color("e9e2d4"))
			_block(mb, t, 17.0, 29.0, 12.0, Color.WHITE, "brick", -6.0)
			_windows(mb, t, 13.0, 8.0, 6, -5.9, Color("e9e2d4"))
			for i in 9:
				var a := PI * i / 9.0
				var b := PI * (i + 1) / 9.0
				mb.beam("concrete", t * Vector3(cos(a) * 6.0, 2.0 + sin(a) * 5.0, -5.7), t * Vector3(cos(b) * 6.0, 2.0 + sin(b) * 5.0, -5.7), 0.7, Color("e9e2d4"))
			_gate(mb, node, t, 20.0, name, Color("7a2b1d"))
			_name(node, t, Vector3(0, 30.2, -5.6), "IUB", 2.6, 16.0)
		"nub":
			_block(mb, t, 32.0, 30.0, 14.0, Color("e9edf2"), "plaster", -3.0)
			_windows(mb, t, 30.0, 4.0, 8, -2.9, Color("1f5f9e"))
			mb.box("gloss", t, Vector3(0, 31.2, -3.5), Vector3(32.4, 2.4, 0.8), Color("14508c"), 2.0, true)
			_gate(mb, node, t, 18.0, name, Color("14508c"))
			_name(node, t, Vector3(0, 31.2, -3.0), "NUB", 1.8, 20.0)
		"green":
			# low permanent campus behind a lawn
			Scenery.panel(mb, "plain", t, -26.0, 26.0, 0.0, 0.1, 0.0, Color("3f7d32"))
			_block(mb, t, 52.0, 19.0, 14.0, Color("f1ede2"), "plaster", -14.0)
			_windows(mb, t, 50.0, 1.5, 5, -13.9, Color("2e7d46"))
			for x in [-22.0, -11.0, 11.0, 22.0]:
				Scenery.palm(mb, t * Vector3(x, 0, -3.0), rng)
			mb.box("gloss", t, Vector3(0, 20.2, -14.4), Vector3(52.4, 2.0, 0.8), Color("1d6b34"), 2.0, true)
			_gate(mb, node, t, 22.0, name, Color("1d6b34"))
			_name(node, t, Vector3(0, 20.2, -13.9), "GREEN UNIVERSITY", 1.6, 40.0)
		"meridien":
			_block(mb, t, 34.0, 8.0, 18.0, Color("cbb99a"), "plaster", -3.0)
			var tower := t * Transform3D(Basis.IDENTITY, Vector3(0, 8.0, -7.0))
			for part in [[-9.0, 0.22], [0.0, 0.0], [9.0, -0.22]]:
				var w := tower * Transform3D(Basis(Vector3.UP, part[1]), Vector3(part[0], 0, -absf(part[0]) * 0.16))
				_block(mb, w, 9.6, 50.0, 9.0, Color("d8c7a6"), "plaster", -0.1)
				_windows(mb, w, 9.0, 0.5, 15, 0.02, Color("b89a68"))
			mb.box("glow", t, Vector3(0, 7.0, 0.5), Vector3(20.0, 0.25, 5.0), Color("ffe2b0"))
			for x in [-9.0, -3.0, 3.0, 9.0]:
				mb.cylinder("metal", t, Vector3(x, 0, 2.6), 0.18, 6.9, Color("c9a96a"), 8)
				Scenery.palm(mb, t * Vector3(x * 1.9, 0, 3.0), rng)
			_name(node, t, Vector3(0, 61.0, -6.0), "LE MÉRIDIEN", 3.2, 27.0, Color("fff1cf"))
			_name(node, t, Vector3(0, 7.9, 3.1), name, 0.9, 18.0, Color("fff1cf"))
		"airport":
			_block(mb, t, 130.0, 11.0, 22.0, Color("e8eaec"), "plaster", -14.0)
			_windows(mb, t, 126.0, 1.0, 3, -13.9, Color("8d969d"))
			# wavy roof
			for k in 26:
				var x := -65.0 + k * 5.0
				var a := 12.0 + sin(k * 0.7) * 1.4
				var b := 12.0 + sin((k + 1) * 0.7) * 1.4
				mb.quad("tin", t * Vector3(x, a, -9.0), t * Vector3(x + 5.0, b, -9.0), t * Vector3(x + 5.0, b + 2.0, -36.0), t * Vector3(x, a + 2.0, -36.0))
			for k in 14:
				mb.cylinder("metal", t, Vector3(-58.5 + k * 9.0, 0, -10.0), 0.3, 11.5, Color("d0d4d8"), 8)
			mb.cylinder("concrete", t, Vector3(74.0, 0, -30.0), 2.6, 34.0, Color("e6e3da"), 12, 2.0)
			mb.cylinder("glass", t, Vector3(74.0, 34.0, -30.0), 3.0, 4.0, Color.WHITE, 12, 4.4)
			mb.cylinder("metal", t, Vector3(74.0, 38.0, -30.0), 4.6, 0.8, Color("888888"), 12, 1.0)
			for k in 3:
				_plane(mb, t * Transform3D(Basis(Vector3.UP, 0.35), Vector3(-44.0 + k * 40.0, 3.2, -62.0)))
			_plane(mb, t * Transform3D(Basis(Vector3.UP, PI / 2) * Basis(Vector3.RIGHT, -0.16), Vector3(-10.0, 48.0, -80.0)))
			mb.box("gloss", t, Vector3(0, 13.6, -10.0), Vector3(84.0, 2.6, 0.6), Color("0b6b3a"), 2.0, true)
			_name(node, t, Vector3(0, 13.6, -9.6), name, 1.7, 80.0)

static func _plane(mb: MB, t: Transform3D) -> void:
	var white := Color("eef1f4")
	var rings := [[-14.0, 0.3], [-11.0, 1.2], [-6.0, 1.8], [7.0, 1.8], [11.0, 1.3], [13.0, 0.3]]
	for r in rings.size() - 1:
		for i in 10:
			var a := TAU * i / 10.0
			var b := TAU * (i + 1) / 10.0
			var p: Array = rings[r]
			var q: Array = rings[r + 1]
			mb.quad("gloss", t * Vector3(cos(a) * p[1], sin(a) * p[1], p[0]), t * Vector3(cos(b) * p[1], sin(b) * p[1], p[0]),
				t * Vector3(cos(b) * q[1], sin(b) * q[1], q[0]), t * Vector3(cos(a) * q[1], sin(a) * q[1], q[0]), white)
	for side in [-1.0, 1.0]:
		mb.box("gloss", t * Transform3D(Basis(Vector3.UP, side * 0.35), Vector3.ZERO), Vector3(side * 8.0, -0.4, 0.0), Vector3(13.0, 0.3, 3.2), white, 2.0, true)
		mb.box("gloss", t, Vector3(side * 3.0, 0.4, -12.0), Vector3(5.0, 0.2, 1.8), white, 2.0, true)
		mb.cylinder("metal", t * Transform3D(Basis(Vector3.RIGHT, PI / 2), Vector3(side * 6.0, -1.5, -0.5)), Vector3.ZERO, 0.85, 3.0, Color("9aa3ab"), 10)
	mb.box("gloss", t, Vector3(0, 3.6, -12.2), Vector3(0.3, 4.6, 2.6), Color("0b6b3a"), 2.0, true)
	mb.box("gloss", t, Vector3(0, 0.1, 0.5), Vector3(3.66, 0.3, 19.0), Color("c62828"), 2.0, true)

## A tall name board on the footpath, ahead of a landmark and facing the driver.
static func pylon(node: Node3D, mb: MB, t: Transform3D, name: String) -> void:
	mb.box("metal", t, Vector3(0, 1.7, 0), Vector3(0.18, 3.4, 0.18), Color("8d949b"))
	mb.box("gloss", t, Vector3(0, 4.2, 0), Vector3(4.6, 1.8, 0.16), Color("12355b"), 2.0, true)
	var words := name.split(" ")
	var half := ceili(words.size() / 2.0)
	var front := t * Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO)
	Scenery.label(node, front, Vector3(0, 4.55 if words.size() > 1 else 4.2, 0.1), " ".join(words.slice(0, half)), 0.55, Color.WHITE, 200.0, 4.3)
	if words.size() > half:
		Scenery.label(node, front, Vector3(0, 3.85, 0.1), " ".join(words.slice(half)), 0.55, Color.WHITE, 200.0, 4.3)

## A green overhead direction sign across the road.
static func gantry(node: Node3D, mb: MB, t: Transform3D, text: String) -> void:
	for x in [-9.0, 9.0]:
		mb.cylinder("metal", t, Vector3(x, 0, 0), 0.18, 7.4, Color("8d949b"), 8)
	mb.beam("metal", t * Vector3(-9, 7.4, 0), t * Vector3(9, 7.4, 0), 0.25, Color("8d949b"))
	mb.box("gloss", t, Vector3(0, 6.6, 0), Vector3(13.0, 1.5, 0.15), Color("0b6b3a"), 2.0, true)
	Scenery.label(node, t * Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO), Vector3(0, 6.6, 0.1), text, 0.75, Color.WHITE, 260.0, 12.4)

## A toll plaza; returns the barrier arms (their pivots), one per lane on each side.
static func toll(node: Node3D, mb: MB, t: Transform3D, text: String, solids: Array, s: float) -> Array:
	var arms := []
	for x in [-9.4, -3.95, 0.0, 3.95, 9.4]:
		mb.box("concrete", t, Vector3(x, 0.15, 0), Vector3(0.9, 0.3, 9.0), Color("d9d6cd"))
		mb.cylinder("metal", t, Vector3(x, 0, 0), 0.2, 5.8, Color("c9ced3"), 8)
		if absf(x) > 1.0 and absf(x) < 9.0:
			mb.box("gloss", t, Vector3(x, 1.5, -0.6), Vector3(0.85, 2.4, 2.2), Color("e8c21a"), 2.0, true)
			mb.box("glass", t, Vector3(x, 2.0, -0.6), Vector3(0.9, 0.8, 2.0), Color.WHITE)
		solids.append([s - 2.5, s + 2.5, x - 0.45, x + 0.45])
	mb.box("gloss", t, Vector3(0, 6.3, 0), Vector3(21.0, 1.0, 8.0), Color("1a4f86"), 2.0, true)
	for x in [-5.9, -2.0, 2.0, 5.9]:
		mb.box("glow", t, Vector3(x, 5.75, 0), Vector3(1.2, 0.06, 0.5), Color.WHITE)
	Scenery.label(node, t * Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO), Vector3(0, 6.35, 4.05), text, 0.7, Color.WHITE, 300.0, 20.0)
	for x in [-5.9, -2.0, 2.0, 5.9]:
		var pivot := Node3D.new()
		var side: float = signf(x)
		pivot.transform = t * Transform3D(Basis.IDENTITY, Vector3(x + side * 1.7, 1.1, -2.6 * signf(x)))
		var arm := MB.new()
		for k in 6:
			arm.box("plain", Transform3D.IDENTITY, Vector3(-side * (0.3 + k * 0.55), 0, 0), Vector3(0.55, 0.12, 0.1), Color("e53935") if k % 2 == 0 else Color("f5f5f5"))
		var mi := MeshInstance3D.new()
		mi.mesh = arm.mesh(Vehicles._mats())
		pivot.add_child(mi)
		node.add_child(pivot)
		arms.append({"node": pivot, "s": s, "lift": -side, "base": pivot.basis})
	return arms

## A traffic police officer with white cap, sleeves and reflective vest, plus a small booth.
static func police(node: Node3D, t: Transform3D, rng: RandomNumberGenerator) -> void:
	var officer := People.make(0 if rng.randf() < 0.7 else 2, false, 110.0)
	officer.transform = t
	node.add_child(officer)
	var mb := MB.new()
	mb.cylinder("paint", Transform3D.IDENTITY, Vector3(0, 1.73, 0), 0.14, 0.11, Color("f4f6f8"), 12, 0.15)
	mb.box("plain", Transform3D.IDENTITY, Vector3(0, 1.74, 0.13), Vector3(0.2, 0.02, 0.1), Color("15171a"))
	mb.box("glow", Transform3D.IDENTITY, Vector3(0, 1.27, 0), Vector3(0.44, 0.34, 0.3), Color("a7c417"))
	mb.box("paint", Transform3D.IDENTITY, Vector3(0, 1.25, 0), Vector3(0.45, 0.06, 0.31), Color("eceff1"))
	mb.beam("metal", Vector3(0.36, 0.9, 0.12), Vector3(0.45, 1.5, 0.3), 0.05, Color("e53935"))
	mb.box("paint", Transform3D.IDENTITY, Vector3(-1.3, 1.1, -0.4), Vector3(1.0, 2.2, 1.0), Color("f4f6f8"))
	mb.box("glass", Transform3D.IDENTITY, Vector3(-1.3, 1.55, -0.4), Vector3(1.02, 0.7, 1.02), Color.WHITE)
	mb.box("paint", Transform3D.IDENTITY, Vector3(-1.3, 2.35, -0.4), Vector3(1.3, 0.25, 1.3), Color("1a3f7a"), 2.0, true)
	var mi := MeshInstance3D.new()
	mi.mesh = mb.mesh(Vehicles._mats())
	mi.transform = t
	mi.visibility_range_end = 200.0
	node.add_child(mi)
	Scenery.label(node, t, Vector3(-1.3, 2.36, 0.27), "ট্রাফিক পুলিশ", 0.22, Color.WHITE, 60.0, 1.2)
