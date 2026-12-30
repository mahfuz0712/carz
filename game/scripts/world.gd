class_name World
extends Node3D
## Streams the road and everything beside it in 80 m pieces around the player.

const CHUNK := 80.0
const BEHIND := 1

var route: Route
var mats: Dictionary
var chunks := {}  # index -> {node, solids, walkers, train}
var building := false  # a piece is being built over several frames
var version := 0      # changes when the road is replaced
var _slice := 0       # when the current frame's share of building began

## Hands the frame back once a few milliseconds have gone into building.
func _breathe(spread: bool) -> void:
	if spread and Time.get_ticks_usec() - _slice > 3500:
		await get_tree().process_frame
		_slice = Time.get_ticks_usec()

func setup(r: Route) -> void:
	route = r
	mats = Mats.build()

## Builds missing pieces, nearest first: `budget` of them at once, or with a budget of 1
## a single piece spread over several frames so the road does not stutter.
func update(s: float, delta: float, budget := 1) -> void:
	var here := int(floor(s / CHUNK))
	for i in chunks.keys():
		if i < here - BEHIND or i > here + int(Quality.now.ahead):
			chunks[i].node.queue_free()
			chunks.erase(i)
	for k in [0, 1, 2, -1, 3, 4, 5, 6, 7, 8, 9]:
		if budget <= 0 or building or k > int(Quality.now.ahead):
			break
		var i: int = here + k
		if not chunks.has(i):
			_make(i, budget == 1 and not chunks.is_empty())
			budget -= 1
	for c in chunks.values():
		for a in c.arms:
			var open: bool = absf(a.s - s) < 26.0
			a.open = move_toward(a.get("open", 0.0), 1.0 if open else 0.0, delta * 2.0)
			a.node.basis = a.base * Basis(Vector3(0, 0, 1), a.open * 1.35 * a.lift)
		for w in c.walkers:
			w.s += w.dir * 1.25 * delta
			if w.s > w.hi or w.s < w.lo:
				w.dir = -w.dir
			w.node.transform = route.frame(w.s, w.x, 0.16)
			w.node.position -= c.node.position
			if w.dir < 0:
				w.node.rotate_y(PI)
		if c.train != null:
			c.train_at = fposmod(c.train_at + delta * 16.0, CHUNK * 3.0)
			c.train.transform = route.frame(c.train_s - CHUNK + c.train_at, 0.0, 9.3)
			c.train.position -= c.node.position

## Builds one piece at once (used while loading).
func build_now(i: int) -> void:
	await _make(i, false)

func _make(i: int, spread: bool) -> void:
	building = true
	var made := version
	var data: Dictionary = await _build(i, spread)
	if made != version:
		data.node.queue_free()
		return
	chunks[i] = data
	building = false

## Throws every piece away and follows another road.
func reset(r: Route) -> void:
	version += 1
	building = false
	for c in chunks.values():
		c.node.queue_free()
	chunks.clear()
	route = r

## Toll plazas and police close to s: the first toll or police post within reach, or an empty array.
func post_near(s: float, key: String, reach: float) -> Array:
	for c in chunks.values():
		for p in c[key]:
			if absf(p[0] - s) < reach:
				return p
	return []

func rebase(delta2: Vector2) -> void:
	route.origin += delta2
	var shift := Vector3(-delta2.x, 0, -delta2.y)
	for c in chunks.values():
		c.node.position += shift

func solids_near(s: float) -> Array:
	var out := []
	for i in [int(floor(s / CHUNK)) - 1, int(floor(s / CHUNK)), int(floor(s / CHUNK)) + 1]:
		if chunks.has(i):
			out.append_array(chunks[i].solids)
	return out

## Flat strip from x0 to x1 (metres left of the centre line).
func _strip(mb: MB, mat: String, s0: float, s1: float, x0: float, x1: float, y := 0.0, col := Color.WHITE, tile := 4.0, y1 := INF) -> void:
	var yb := y if y1 == INF else y1
	var n := maxi(1, int(ceil((s1 - s0) / 10.0)))
	for j in n:
		var a := s0 + (s1 - s0) * j / n
		var b := s0 + (s1 - s0) * (j + 1) / n
		var uv := Rect2(x0 / tile, fposmod(a / tile, 64.0), (x1 - x0) / tile, (b - a) / tile)
		mb.quad(mat, route.at(a, x1, yb), route.at(a, x0, y), route.at(b, x0, y), route.at(b, x1, yb), col, uv)

## Upright strip at x, facing the given side (+1 faces left, -1 faces right).
func _wall(mb: MB, mat: String, s0: float, s1: float, x: float, y0: float, y1: float, face: float, col := Color.WHITE, tile := 3.0) -> void:
	for j in 8:
		var a := s0 + (s1 - s0) * j / 8.0
		var b := s0 + (s1 - s0) * (j + 1) / 8.0
		var uv := Rect2(fposmod(a / tile, 64.0), 0, (b - a) / tile, (y1 - y0) / tile)
		if face < 0:
			mb.quad(mat, route.at(a, x, y0), route.at(b, x, y0), route.at(b, x, y1), route.at(a, x, y1), col, uv)
		else:
			mb.quad(mat, route.at(b, x, y0), route.at(a, x, y0), route.at(a, x, y1), route.at(b, x, y1), col, uv)

func _side(x: float, s: float) -> Transform3D:
	# A frame at (s, x) whose +Z looks back at the road.
	return route.frame(s, x) * Transform3D(Basis(Vector3.UP, -signf(x) * PI / 2), Vector3.ZERO)

func _build(i: int, spread := false) -> Dictionary:
	_slice = Time.get_ticks_usec()
	var node := Node3D.new()
	var data := {"node": node, "solids": [], "walkers": [], "train": null, "train_at": 0.0, "train_s": 0.0, "arms": [], "tolls": [], "police": []}
	var s0 := i * CHUNK
	var s1 := s0 + CHUNK
	var mid := s0 + CHUNK * 0.5
	var leg := route.leg_at(maxf(mid, 0.0))
	var city := route.city_at(maxf(mid, 0.0))
	var rng := RandomNumberGenerator.new()
	rng.seed = hash(Vector2i(i, leg.seed))
	var mb := MB.new()
	if not route.real.is_empty():
		await _real(data, mb, s0, s1, rng, i, spread, leg)
		mb.into(node, mats)
		add_child(node)
		return data
	if city != "":
		await _city(data, mb, s0, s1, city, rng, i, spread)
	else:
		var biome: String = Data.CITIES[leg.from if mid - leg.start < (leg.end - leg.start) * 0.5 else leg.to][2]
		var bridge := hash(Vector2i(int(floor(i / 3.0)), leg.seed)) % (4 if biome == "river" else 11) == 1
		if bridge:
			_bridge(data, mb, s0, s1, rng)
		else:
			_highway(data, mb, s0, s1, biome, rng, i, leg)
	for end in [leg.start, leg.end]:
		if end >= s0 and end < s1 and end > 0.0:
			_arch(mb, node, end, Lang.city(leg.to if end == leg.end else leg.from))
	mb.into(node, mats)
	add_child(node)
	return data

func _real(data: Dictionary, mb: MB, s0: float, s1: float, rng: RandomNumberGenerator, i: int, spread: bool, leg: Dictionary) -> void:
	var node: Node3D = data.node
	var mid := maxf(s0 + CHUNK * 0.5, 0.0)
	var kind := route.kind_at(mid)
	match kind:
		"city":
			await _city(data, mb, s0, s1, "dhaka", rng, i, spread)
		"ramp", "elevated":
			RealWorld.elevated(self, data, mb, s0, s1, rng)
		"bridge":
			var from := 0.0
			for part in route.real.parts:
				if part[1] == "bridge":
					from = part[0]
			RealWorld.padma(self, data, mb, s0, s1, rng, from)
		"airport":
			RealWorld.airport(self, data, mb, s0, s1, rng)
		_:
			_highway(data, mb, s0, s1, "river" if route.real.en.contains("Padma") else "plain", rng, i, leg)
	for p in route.real.places:
		var at: float = p[0]
		if at < s0 or at >= s1:
			continue
		var name: String = Lang.t(p[3], p[4])
		match p[2]:
			"sign":
				Landmarks.gantry(node, mb, route.frame(at), name)
			"toll":
				data.arms.append_array(Landmarks.toll(node, mb, route.frame(at), name, data.solids, at))
				data.tolls.append([at, name])
				Landmarks.police(node, _side(10.6, at - 14.0), rng)
				data.police.append([at - 14.0, 10.6])
			_:
				var side := float(p[1])
				var airport: bool = p[2] == "airport"
				# set back and turned towards the oncoming driver, so it is seen on the way in
				var yaw := Basis(Vector3.UP, -side * (0.35 if airport else 0.5))
				Landmarks.build(p[2], node, mb, _side(side * (48.0 if airport else 27.0), at) * Transform3D(yaw, Vector3.ZERO), name, rng)
				data.solids.append([at - Landmarks.SPAN[p[2]] * 0.5, at + Landmarks.SPAN[p[2]] * 0.5, minf(side * 14.0, side * 60.0), maxf(side * 14.0, side * 60.0)])
				Landmarks.pylon(node, mb, route.frame(at - 40.0, side * 10.4), name)

## True when a named building stands on this side of the road at s.
func _taken(side: float, s: float) -> bool:
	if route.real.is_empty():
		return false
	for p in route.real.places:
		var half: float = Landmarks.SPAN.get(p[2], 0.0) * 0.5
		if p[1] != 0 and signf(float(p[1])) == side and s > p[0] - half - 70.0 and s < p[0] + half + 10.0:
			return true
	return false

func _markings(mb: MB, s0: float, s1: float, half: float) -> void:
	for x in [-half + 0.3, half - 0.45]:
		_strip(mb, "plain", s0, s1, x, x + 0.15, 0.012, Color("e8e6dc"))
	for x in [-3.9, 3.75]:
		var s := s0
		while s < s1:
			_strip(mb, "plain", s, s + 4.0, x, x + 0.15, 0.012, Color("e8e6dc"))
			s += 10.0

func _city(data: Dictionary, mb: MB, s0: float, s1: float, city: String, rng: RandomNumberGenerator, i: int, spread: bool) -> void:
	var node: Node3D = data.node
	var size: int = Data.CITIES[city][3]
	var biome: String = Data.CITIES[city][2]
	_strip(mb, "asphalt", s0, s1, -7.8, 7.8, 0.0, Color.WHITE, 5.0)
	_markings(mb, s0, s1, 7.8)
	# median
	_strip(mb, "soil", s0, s1, -0.55, 0.55, 0.3, Color.WHITE, 2.0)
	for k in 40:
		var s := s0 + k * 2.0
		var col := Color("e8e6e0") if k % 2 == 0 else Color("232427")
		_strip(mb, "plain", s, s + 2.0, 0.42, 0.6, 0.31, col)
		_strip(mb, "plain", s, s + 2.0, -0.6, -0.42, 0.31, col)
		_wall(mb, "plain", s, s + 2.0, 0.6, 0.0, 0.31, 1.0, col)
		_wall(mb, "plain", s, s + 2.0, -0.6, 0.0, 0.31, -1.0, col)
	for k in 14:
		Scenery.bush(mb, route.at(s0 + rng.randf() * 80.0, rng.randf_range(-0.2, 0.2), 0.28), rng.randf_range(0.2, 0.42), rng)
	if city != "dhaka":
		for k in 2:
			if rng.randf() < 0.6:
				Scenery.tree(mb, route.at(s0 + 20.0 + k * 40.0, 0.0, 0.3), rng, "flower" if rng.randf() < 0.15 else "leaves")
	data.solids.append([s0, s1, -0.6, 0.6])
	for side in [-1.0, 1.0]:
		var near_x: float = side * 7.8
		var far_x: float = side * 11.4
		_strip(mb, "paver", s0, s1, minf(near_x, far_x), maxf(near_x, far_x), 0.16, Color.WHITE, 2.4)
		for k in 16:
			var s := s0 + k * 5.0
			_wall(mb, "plain", s, s + 5.0, near_x, 0.0, 0.16, -side, Color("e8e6e0") if k % 2 == 0 else Color("232427"))
			_strip(mb, "plain", s, s + 5.0, minf(near_x, near_x + side * 0.22), maxf(near_x, near_x + side * 0.22), 0.165, Color("e8e6e0") if k % 2 == 0 else Color("232427"))
		_strip(mb, "concrete", s0, s1, minf(far_x, side * 26.0), maxf(far_x, side * 26.0), 0.0, Color("b5b0a6"))
		_strip(mb, "soil", s0, s1, minf(side * 26.0, side * 130.0), maxf(side * 26.0, side * 130.0), -0.02, Color.WHITE, 12.0)
		# shop houses
		var s := s0
		var special := rng.randi() % 14
		while s < s1 - 4.0:
			await _breathe(spread)
			var w := minf(rng.randf_range(7.0, 13.0), s1 - s)
			if s1 - s - w < 5.0:
				w = s1 - s
			if _taken(side, s + w * 0.5):
				s += w
				continue
			var t := _side(side * 12.6, s + w * 0.5)
			if special == 0 and w > 12.0:
				Scenery.mosque(mb, t * Transform3D(Basis.IDENTITY, Vector3(0, 0, -3)))
				special = -1
			else:
				var floors := rng.randi_range(1, 2 + size)
				if size == 3 and rng.randf() < 0.22:
					floors = rng.randi_range(7, 10)
				Scenery.building(node, mb, t, w - rng.randf_range(0.0, 0.5), floors, rng, true)
			s += w
		await _breathe(spread)
		# a second row fills the skyline
		for k in 5:
			await _breathe(spread)
			if _taken(side, s0 + k * 16.0 + 8.0):
				continue
			var t := _side(side * rng.randf_range(30.0, 62.0), s0 + k * 16.0 + 8.0)
			var height := rng.randf_range(8.0, 10.0 + size * 8.0)
			var col := Color(Scenery.pick(rng, Scenery.WALLS))
			Scenery.panel(mb, "facade_a" if k % 2 == 0 else "facade_c", t, -5.5, 5.5, 0.0, height, 0.0, col, Rect2(0, 0, 3, height / 3.0))
			for e in [-1.0, 1.0]:
				var st := t * Transform3D(Basis(Vector3.UP, e * PI / 2), Vector3(e * 5.5, 0, -4))
				Scenery.panel(mb, "plaster", st, -4, 4, 0.0, height, 0.0, col.darkened(0.15), Rect2(0, 0, 3, height / 3.0))
			mb.box("concrete", t, Vector3(0, height, -4), Vector3(11, 0.3, 8), Color("9a948a"))
		data.solids.append([s0, s1, minf(side * 11.4, side * 40.0), maxf(side * 11.4, side * 40.0)])
		# lamp posts, utility poles and their tangle of wires
		for k in 2:
			await _breathe(spread)
			var ps: float = s0 + 12.0 + k * 40.0 + (20.0 if side > 0 else 0.0)
			var x: float = side * 8.4
			mb.cylinder("concrete", Transform3D.IDENTITY, route.at(ps, x), 0.16, 8.6, Color.WHITE, 8, 0.11)
			data.solids.append([ps - 0.2, ps + 0.2, x - 0.2, x + 0.2])
			var head := route.at(ps, side * 6.9, 8.3)
			mb.beam("metal", route.at(ps, x, 8.4), head, 0.09, Color("555555"))
			mb.box("glow", Transform3D.IDENTITY, head, Vector3(0.45, 0.14, 0.45), Color.WHITE)
		for w in 5:
			await _breathe(spread)
			var y := 6.4 + w * 0.28
			var x: float = side * (8.4 + (w % 2) * 0.12)
			var sag := rng.randf_range(0.25, 0.8)
			for k in 8:
				var a := s0 + k * 10.0
				var ya := y - sag * sin(fposmod(a - 12.0, 40.0) / 40.0 * PI)
				var yb := y - sag * sin(fposmod(a - 2.0, 40.0) / 40.0 * PI)
				mb.beam("plain", route.at(a, x, ya), route.at(a + 10.0, x, yb), 0.025, Color("111111"))
		# street trees
		for k in 2:
			await _breathe(spread)
			if rng.randf() < 0.55:
				var ts := s0 + rng.randf_range(2.0, 38.0) + k * 40.0
				var pos := route.at(ts, side * 9.0, 0.16)
				if biome == "sea":
					Scenery.palm(mb, pos, rng)
				else:
					Scenery.tree(mb, pos, rng, "flower" if rng.randf() < 0.18 else "leaves")
				data.solids.append([ts - 0.35, ts + 0.35, side * 9.0 - 0.35, side * 9.0 + 0.35])
		# people
		await _breathe(spread)
		for k in (3 if Quality.now.people >= 0.75 else 1):
			await _breathe(spread)
			var ps := s0 + rng.randf_range(4.0, 76.0)
			var x: float = side * rng.randf_range(9.6, 11.0)
			var walking := rng.randf() < 0.7
			var p := People.make(rng.randi(), walking, 75.0 * Quality.now.people)
			node.add_child(p)
			if walking:
				data.walkers.append({"node": p, "s": ps, "x": x, "dir": -1.0 if rng.randf() < 0.5 else 1.0, "lo": s0 + 2.0, "hi": s1 - 2.0})
				p.transform = route.frame(ps, x, 0.16)
			else:
				p.transform = route.frame(ps, x, 0.16) * Transform3D(Basis(Vector3.UP, -side * PI / 2 + rng.randf_range(-0.6, 0.6)), Vector3.ZERO)
		if rng.randf() < 0.35:
			var rs := s0 + rng.randf_range(10.0, 70.0)
			var r: Node3D = Vehicles.traffic("rickshaw", rng.randi()).node
			r.transform = route.frame(rs, side * 7.1)
			if side < 0:
				r.rotate_y(PI)
			node.add_child(r)
			data.solids.append([rs - 1.2, rs + 1.2, side * 7.1 - 0.6, side * 7.1 + 0.6])
	if side_police(i):
		Landmarks.police(node, _side(9.6, s0 + 44.0), rng)
		data.police.append([s0 + 44.0, 9.6])
	if city == "dhaka" and (route.real.is_empty() or (s0 < 500.0 and route.real.en.begins_with("Farmgate"))):
		_metro(data, mb, s0, s1, i)
	if biome == "hill":
		_hills(mb, s0, s1, rng, 70.0, 28.0, "grass")
	if city == "chattogram" and i % 3 == 0:
		Scenery.crane(mb, _side(-75.0, s0 + 40.0))

func side_police(i: int) -> bool:
	return posmod(i, 9) == 3

func _metro(data: Dictionary, mb: MB, s0: float, s1: float, i: int) -> void:
	for k in 2:
		var s := s0 + 20.0 + k * 40.0
		var t := route.frame(s)
		mb.box("concrete", t, Vector3(0, 3.8, 0), Vector3(0.8, 7.6, 0.8), Color("d8d5cc"))
		for face in 4:
			var ft := t * Transform3D(Basis(Vector3.UP, face * PI / 2), Vector3.ZERO)
			Scenery.panel(mb, "mural", ft, -0.405, 0.405, 0.6, 3.6, 0.405)
		mb.box("concrete", t, Vector3(0, 7.9, 0), Vector3(5.6, 0.7, 1.4), Color("d8d5cc"), 2.0, true)
	for k in 8:
		var a := s0 + k * 10.0
		var b := a + 10.0
		mb.quad("concrete", route.at(a, -3.0, 8.25), route.at(a, 3.0, 8.25), route.at(b, 3.0, 8.25), route.at(b, -3.0, 8.25), Color("b9b6ae"), Rect2(0, 0, 3, 5))
		for x in [-3.0, 3.0]:
			_wall(mb, "concrete", a, b, x, 8.25, 9.45, signf(x), Color("e2dfd6"))
			_wall(mb, "concrete", a, b, x, 8.25, 9.45, -signf(x), Color("bbb8b0"))
	_strip(mb, "concrete", s0, s1, -3.0, 3.0, 9.0, Color("9b988f"))
	for gx in [-2.4, -0.8, 0.8, 2.4]:
		for face in [-1.0, 1.0]:
			_wall(mb, "concrete", s0, s1, gx + face * 0.22, 7.75, 8.25, face, Color("cfccc3"))
	if posmod(i, 6) == 0:
		var train := Node3D.new()
		var tb := MB.new()
		for c in 3:
			var z := c * 12.4 - 12.4
			tb.box("gloss", Transform3D.IDENTITY, Vector3(0, 1.6, z), Vector3(2.9, 2.7, 12.0), Color("e9edf0"), 2.0, true)
			tb.box("gloss", Transform3D.IDENTITY, Vector3(0, 0.7, z), Vector3(2.94, 0.45, 12.02), Color("0a7d4f"))
			tb.box("glass", Transform3D.IDENTITY, Vector3(0, 2.0, z), Vector3(2.93, 0.95, 10.6), Color.WHITE)
		var mi := MeshInstance3D.new()
		mi.mesh = tb.mesh(mats)
		train.add_child(mi)
		data.node.add_child(train)
		data.train = train
		data.train_s = s0

func _ground_noise(s: float, k: int) -> float:
	return 0.5 + 0.28 * sin(s * 0.021 + k * 1.7) + 0.22 * sin(s * 0.057 + k * 4.1)

func _hills(mb: MB, s0: float, s1: float, rng: RandomNumberGenerator, start: float, height: float, mat: String) -> void:
	for side in [-1.0, 1.0]:
		var rows := [start, start + 18.0, start + 42.0, start + 80.0]
		var scale := [0.0, 0.55, 1.0, 0.35]
		for r in 3:
			for k in 8:
				var a := s0 + k * 10.0
				var b := a + 10.0
				var h := func(s: float, row: int) -> float:
					return -0.3 + scale[row] * height * _ground_noise(s, int(side) + 2 + row)
				var p00 := route.at(a, side * rows[r], h.call(a, r))
				var p10 := route.at(b, side * rows[r], h.call(b, r))
				var p01 := route.at(a, side * rows[r + 1], h.call(a, r + 1))
				var p11 := route.at(b, side * rows[r + 1], h.call(b, r + 1))
				var shade := Color(0.75, 0.82, 0.7)
				if side > 0:
					mb.quad(mat, p00, p10, p11, p01, shade, Rect2(0, 0, 1, 2))
				else:
					mb.quad(mat, p10, p00, p01, p11, shade, Rect2(0, 0, 1, 2))
				if r < 2 and rng.randf() < 0.3:
					Scenery.bush(mb, p01.lerp(p11, rng.randf()) - Vector3(0, 1.0, 0), rng.randf_range(2.0, 3.6), rng)

func _highway(data: Dictionary, mb: MB, s0: float, s1: float, biome: String, rng: RandomNumberGenerator, i: int, leg: Dictionary) -> void:
	var node: Node3D = data.node
	_strip(mb, "asphalt", s0, s1, -7.8, 7.8, 0.0, Color.WHITE, 5.0)
	_markings(mb, s0, s1, 7.8)
	for x in [-0.28, 0.13]:
		_strip(mb, "plain", s0, s1, x, x + 0.15, 0.012, Color("f0b90b"))
	for side in [-1.0, 1.0]:
		_strip(mb, "soil", s0, s1, minf(side * 7.8, side * 10.2), maxf(side * 7.8, side * 10.2), -0.01, Color.WHITE, 4.0)
		var sea: bool = biome == "sea" and side < 0
		var field := "paddy" if biome in ["plain", "river"] and posmod(i / 3 + int(side), 3) != 0 else "grass"
		if sea:
			_strip(mb, "soil", s0, s1, -34.0, -10.2, -0.25, Color(1.55, 1.4, 1.1), 6.0)
			_strip(mb, "water", s0, s1, -420.0, -34.0, -0.5, Color("17627a"), 14.0)
		else:
			# verge slopes down to the fields
			var near_x: float = side * 10.2
			var low: float = side * 13.5
			if side > 0:
				_strip(mb, "grass", s0, s1, near_x, low, -0.01, Color.WHITE, 5.0, -0.6)
			else:
				_strip(mb, "grass", s0, s1, low, near_x, -0.6, Color.WHITE, 5.0, -0.01)
			_strip(mb, field, s0, s1, minf(low, side * 45.0), maxf(low, side * 45.0), -0.6, Color.WHITE, 9.0)
			_strip(mb, "grass", s0, s1, minf(side * 45.0, side * 200.0), maxf(side * 45.0, side * 200.0), -0.62, Color(0.85, 0.9, 0.8), 11.0)
		# roadside trees
		var s := s0 + rng.randf() * 6.0
		while s < s1:
			var x: float = side * rng.randf_range(10.8, 12.6)
			if rng.randf() < 0.72:
				var pos := route.at(s, x, -0.3)
				if sea or rng.randf() < (0.5 if biome == "river" else 0.12):
					Scenery.palm(mb, pos, rng)
				else:
					Scenery.tree(mb, pos, rng, "mango" if biome == "mango" else ("flower" if rng.randf() < 0.08 else "leaves"))
				data.solids.append([s - 0.4, s + 0.4, x - 0.4, x + 0.4])
			s += rng.randf_range(9.0, 15.0)
		if sea:
			continue
		# villages and the far tree line
		if rng.randf() < 0.55:
			var hs := s0 + rng.randf_range(10.0, 50.0)
			for k in rng.randi_range(1, 3):
				var x: float = side * rng.randf_range(20.0, 34.0)
				Scenery.house(mb, _side(x, hs + k * 11.0), rng)
				Scenery.tree(mb, route.at(hs + k * 11.0 + 5.0, x + side * 3.0, -0.6), rng, "mango")
				data.solids.append([hs + k * 11.0 - 4.0, hs + k * 11.0 + 4.0, minf(x - 4.0 * side, x + 4.0 * side), maxf(x - 4.0 * side, x + 4.0 * side)])
		if biome == "mango":
			for k in 8:
				for row in 3:
					Scenery.tree(mb, route.at(s0 + k * 10.0 + 3.0, side * (22.0 + row * 9.0), -0.6), rng, "mango")
		if biome == "tea":
			for row in 9:
				for k in 26:
					Scenery.bush(mb, route.at(s0 + k * 3.1, side * (15.0 + row * 2.5), -0.6), 0.85, rng, "tea")
		for k in 9:
			var fs := s0 + k * 9.0 + rng.randf() * 6.0
			Scenery.bush(mb, route.at(fs, side * rng.randf_range(85.0, 130.0), -0.8), rng.randf_range(4.0, 7.5), rng, "mango" if k % 3 == 0 else "leaves")
	if biome == "hill":
		_hills(mb, s0, s1, rng, 22.0, 26.0, "grass")
	elif biome == "tea":
		_hills(mb, s0, s1, rng, 48.0, 14.0, "grass")
	# electric poles and wires
	var x := 15.0
	for k in 2:
		mb.cylinder("concrete", Transform3D.IDENTITY, route.at(s0 + k * 40.0, x, -0.6), 0.18, 9.0, Color.WHITE, 8, 0.12)
		mb.beam("concrete", route.at(s0 + k * 40.0, x - 0.8, 8.1), route.at(s0 + k * 40.0, x + 0.8, 8.1), 0.1)
		for w in [-0.7, 0.0, 0.7]:
			for p in 4:
				var a := s0 + k * 40.0 + p * 10.0
				mb.beam("plain", route.at(a, x + w, 8.2 - 0.6 * sin(p / 4.0 * PI)), route.at(a + 10.0, x + w, 8.2 - 0.6 * sin((p + 1) / 4.0 * PI)), 0.025, Color("111111"))
	if biome != "sea" and posmod(i, 5) == 2:
		var side := 1.0 if rng.randf() < 0.5 else -1.0
		Scenery.tea_stall(node, mb, _side(side * 13.0, s0 + 40.0), rng)
		data.solids.append([s0 + 37.0, s0 + 43.0, minf(side * 11.5, side * 17.0), maxf(side * 11.5, side * 17.0)])
	if posmod(i, 7) == 4 and route.real.is_empty():
		var t := route.frame(s0 + 20.0, 9.4) * Transform3D(Basis(Vector3.UP, PI), Vector3.ZERO)
		for px in [-1.3, 1.3]:
			mb.cylinder("metal", t, Vector3(px, 0, 0), 0.07, 2.4, Color("bbbbbb"), 6)
		mb.box("gloss", t, Vector3(0, 2.9, 0), Vector3(3.6, 1.3, 0.1), Color("0b6b3a"), 2.0, true)
		var km := int(ceil((leg.end - s0) / (leg.end - leg.start) * Data.road_km(leg.from, leg.to)))
		Scenery.label(node, t, Vector3(0, 3.18, 0.07), Lang.city(leg.to), 0.52, Color.WHITE, 160.0, 3.3)
		Scenery.label(node, t, Vector3(0, 2.6, 0.07), Lang.number(maxi(km, 1)) + Lang.t(" কিমি", " km"), 0.46, Color.WHITE, 160.0)

func _bridge(data: Dictionary, mb: MB, s0: float, s1: float, rng: RandomNumberGenerator) -> void:
	_strip(mb, "asphalt", s0, s1, -7.8, 7.8, 0.0, Color.WHITE, 5.0)
	_markings(mb, s0, s1, 7.8)
	for x in [-0.28, 0.13]:
		_strip(mb, "plain", s0, s1, x, x + 0.15, 0.012, Color("f0b90b"))
	for side in [-1.0, 1.0]:
		_strip(mb, "concrete", s0, s1, minf(side * 7.8, side * 10.0), maxf(side * 7.8, side * 10.0), 0.02)
		_wall(mb, "concrete", s0, s1, side * 10.0, -1.4, 0.02, side, Color("c8c4ba"))
		_wall(mb, "concrete", s0, s1, side * 9.6, 0.0, 0.5, -side)
		for k in 27:
			mb.cylinder("metal", Transform3D.IDENTITY, route.at(s0 + k * 3.0, side * 9.6, 0.5), 0.07, 0.8, Color("2a6db0"), 6)
		for y in [0.9, 1.3]:
			for k in 8:
				mb.beam("metal", route.at(s0 + k * 10.0, side * 9.6, y), route.at(s0 + k * 10.0 + 10.0, side * 9.6, y), 0.09, Color("2a6db0"))
		data.solids.append([s0, s1, minf(side * 9.5, side * 60.0), maxf(side * 9.5, side * 60.0)])
		_strip(mb, "water", s0, s1, minf(0.0, side * 420.0), maxf(0.0, side * 420.0), -7.0, Color("5d6a4a"), 16.0)
		for k in 6:
			var fs := s0 + rng.randf() * 80.0
			Scenery.bush(mb, route.at(fs, side * rng.randf_range(110.0, 190.0), -7.0), rng.randf_range(5.0, 9.0), rng)
		if rng.randf() < 0.5:
			var t := route.frame(s0 + rng.randf() * 60.0, side * rng.randf_range(25.0, 70.0), -6.9) * Transform3D(Basis(Vector3.UP, rng.randf() * TAU), Vector3.ZERO)
			mb.box("plain", t, Vector3(0, 0.25, 0), Vector3(1.6, 0.6, 6.0), Color("5a3b22"), 2.0, true)
			mb.quad("tin", t * Vector3(-0.9, 1.3, 1.5), t * Vector3(0, 1.8, 1.5), t * Vector3(0, 1.8, -1.0), t * Vector3(-0.9, 1.3, -1.0))
			mb.quad("tin", t * Vector3(0, 1.8, 1.5), t * Vector3(0.9, 1.3, 1.5), t * Vector3(0.9, 1.3, -1.0), t * Vector3(0, 1.8, -1.0))
	for k in 2:
		var t := route.frame(s0 + 20.0 + k * 40.0)
		mb.box("concrete", t, Vector3(0, -1.0, 0), Vector3(19.0, 0.9, 2.0), Color("c2beb4"), 2.0, true)
		for x in [-6.0, 6.0]:
			mb.cylinder("concrete", t, Vector3(x, -8.0, 0), 0.9, 7.0, Color("b8b4aa"), 10)

func _arch(mb: MB, node: Node3D, s: float, name: String) -> void:
	var t := route.frame(s)
	for x in [-10.4, 10.4]:
		mb.box("gloss", t, Vector3(x, 3.6, 0), Vector3(0.7, 7.2, 0.7), Color("0b6b3a"))
	mb.box("gloss", t, Vector3(0, 7.7, 0), Vector3(21.6, 1.7, 0.5), Color("0b6b3a"), 2.0, true)
	for face in [0.0, PI]:
		var ft := t * Transform3D(Basis(Vector3.UP, face + PI), Vector3.ZERO)
		Scenery.label(node, ft, Vector3(0, 7.7, 0.28), Lang.t("স্বাগতম  —  ", "WELCOME  —  ") + name, 1.05, Color("fff8e1"), 320.0, 20.0)
