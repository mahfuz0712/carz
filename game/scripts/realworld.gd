class_name RealWorld
## The stretches of a real route that the endless road does not have: elevated deck, Padma bridge, airport.

static func deck_edges(world: World, data: Dictionary, mb: MB, s0: float, s1: float) -> void:
	world._strip(mb, "asphalt", s0, s1, -7.8, 7.8, 0.0, Color.WHITE, 5.0)
	world._markings(mb, s0, s1, 7.8)
	world._strip(mb, "concrete", s0, s1, -0.3, 0.3, 0.02)
	for x in [-0.3, 0.3]:
		world._wall(mb, "concrete", s0, s1, x, 0.0, 0.75, signf(x), Color("e8e6e0"))
	world._strip(mb, "concrete", s0, s1, -0.3, 0.3, 0.75, Color("d8d5cc"))
	data.solids.append([s0, s1, -0.35, 0.35])
	for side in [-1.0, 1.0]:
		world._strip(mb, "concrete", s0, s1, minf(side * 7.8, side * 8.6), maxf(side * 7.8, side * 8.6), 0.02)
		world._wall(mb, "concrete", s0, s1, side * 8.1, 0.0, 0.95, -side, Color("d8d5cc"))
		world._wall(mb, "concrete", s0, s1, side * 8.6, -1.6, 0.95, side, Color("bdb9b0"))
		for k in 8:
			var a := s0 + k * 10.0
			mb.beam("metal", world.route.at(a, side * 8.3, 1.3), world.route.at(a + 10.0, side * 8.3, 1.3), 0.1, Color("7f8a94"))
			mb.beam("metal", world.route.at(a, side * 8.3, 0.9), world.route.at(a, side * 8.3, 1.3), 0.08, Color("7f8a94"))
		data.solids.append([s0, s1, minf(side * 8.0, side * 60.0), maxf(side * 8.0, side * 60.0)])
		for k in 2:
			var ps: float = s0 + 20.0 + k * 40.0
			mb.cylinder("metal", Transform3D.IDENTITY, world.route.at(ps, side * 8.4), 0.14, 8.0, Color("a7aeb5"), 8, 0.09)
			var head := world.route.at(ps, side * 6.8, 8.1)
			mb.beam("metal", world.route.at(ps, side * 8.4, 8.0), head, 0.09, Color("a7aeb5"))
			mb.box("glow", Transform3D.IDENTITY, head, Vector3(0.5, 0.14, 0.5), Color.WHITE)

## Elevated expressway: the city lies below.
static func elevated(world: World, data: Dictionary, mb: MB, s0: float, s1: float, rng: RandomNumberGenerator) -> void:
	deck_edges(world, data, mb, s0, s1)
	var route := world.route
	var depth := route.depth_at((s0 + s1) * 0.5)
	for k in 2:
		var ps := s0 + 10.0 + k * 40.0
		var d := route.depth_at(ps)
		if d > 2.5:
			var t := route.frame(ps)
			mb.cylinder("concrete", t, Vector3(0, -d, 0), 1.1, d - 1.6, Color("cfccc3"), 12)
			mb.box("concrete", t, Vector3(0, -1.2, 0), Vector3(16.4, 1.2, 2.4), Color("cfccc3"), 2.0, true)
	for side in [-1.0, 1.0]:
		# ramp edges drop to the street
		for k in 8:
			var a := s0 + k * 10.0
			world._strip(mb, "concrete", a, a + 10.0, minf(side * 9.0, side * 17.0), maxf(side * 9.0, side * 17.0), -route.depth_at(a + 5.0) - 0.03, Color("b5b0a6"))
		world._strip(mb, "soil", s0, s1, minf(side * 17.0, side * 190.0), maxf(side * 17.0, side * 190.0), -depth - 0.05, Color.WHITE, 14.0)
		for row in [[22.0, 5], [44.0, 4], [72.0, 3]]:
			for k in row[1]:
				var w: float = 80.0 / row[1]
				var t := world._side(side * (row[0] + rng.randf_range(-3.0, 5.0)), s0 + k * w + w * 0.5)
				var h := rng.randf_range(7.0, 22.0)
				if rng.randf() < 0.1:
					h = rng.randf_range(24.0, 38.0)
				var col := Color(Scenery.pick(rng, Scenery.WALLS))
				var base := t * Transform3D(Basis.IDENTITY, Vector3(0, -depth, 0))
				var bw: float = w - rng.randf_range(2.0, 5.0)
				mb.box("plaster", base, Vector3(0, h * 0.5, -5.0), Vector3(bw, h, 9.0), col.darkened(0.1), 3.0)
				Scenery.panel(mb, ["facade_a", "facade_b", "facade_c"][rng.randi() % 3], base, -bw * 0.5, bw * 0.5, 0.0, h, -0.45, col, Rect2(0, 0, roundf(bw / 3.0), h / 3.0))
				mb.cylinder("gloss", base, Vector3(rng.randf_range(-bw * 0.3, bw * 0.3), h, -6.0), 0.7, 1.3, Color("1e88e5"), 8)
		for k in 4:
			Scenery.tree(mb, route.at(s0 + 10.0 + k * 20.0, side * 13.0, -depth), rng)

## The Padma bridge: a steel truss on tall piers over a very wide river.
static func padma(world: World, data: Dictionary, mb: MB, s0: float, s1: float, rng: RandomNumberGenerator, from: float) -> void:
	deck_edges(world, data, mb, s0, s1)
	var route := world.route
	var steel := Color("9aa3a8")
	world._strip(mb, "river", s0, s1, -700.0, 700.0, -16.0, Color("6f7f62"), 60.0)
	for side in [-7.6, 7.6]:
		world._strip(mb, "concrete", s0, s1, side - 0.4, side + 0.4, -8.6, Color("8d949a"))
		for k in 5:
			var a := s0 + k * 16.0
			mb.beam("metal", route.at(a, side, -1.5), route.at(a + 8.0, side, -8.6), 0.55, steel)
			mb.beam("metal", route.at(a + 8.0, side, -8.6), route.at(a + 16.0, side, -1.5), 0.55, steel)
			mb.beam("metal", route.at(a, side, -8.6), route.at(a + 16.0, side, -8.6), 0.6, steel)
	# piers every 150 m, one for each span
	var pier := from + ceilf((s0 - from) / 150.0) * 150.0
	while pier < s1:
		var t := route.frame(pier)
		mb.box("concrete", t, Vector3(0, -10.0, 0), Vector3(17.0, 2.4, 7.0), Color("c2beb4"), 3.0, true)
		for x in [-5.0, 0.0, 5.0]:
			mb.cylinder("concrete", t, Vector3(x, -16.5, 0), 1.3, 6.0, Color("b8b4aa"), 12)
		pier += 150.0
	for side in [-1.0, 1.0]:
		for k in 3:
			Scenery.bush(mb, route.at(s0 + rng.randf() * 80.0, side * rng.randf_range(520.0, 660.0), -16.0), rng.randf_range(9.0, 16.0), rng)
		if rng.randf() < 0.3:
			var t := route.frame(s0 + rng.randf() * 60.0, side * rng.randf_range(40.0, 260.0), -15.9) * Transform3D(Basis(Vector3.UP, rng.randf() * TAU), Vector3.ZERO)
			mb.box("plain", t, Vector3(0, 0.5, 0), Vector3(3.2, 1.2, 12.0), Color("5a3b22"), 2.0, true)
			mb.box("tin", t, Vector3(0, 1.8, -1.0), Vector3(2.6, 1.2, 4.5), Color.WHITE, 2.0, true)

static func airport(world: World, data: Dictionary, mb: MB, s0: float, s1: float, rng: RandomNumberGenerator) -> void:
	world._strip(mb, "asphalt", s0, s1, -7.8, 7.8, 0.0, Color.WHITE, 5.0)
	world._markings(mb, s0, s1, 7.8)
	for side in [-1.0, 1.0]:
		world._strip(mb, "paver", s0, s1, minf(side * 7.8, side * 11.4), maxf(side * 7.8, side * 11.4), 0.02, Color.WHITE, 2.4)
		world._strip(mb, "concrete", s0, s1, minf(side * 11.4, side * 95.0), maxf(side * 11.4, side * 95.0), -0.02, Color("b9b6ae"), 8.0)
		world._strip(mb, "grass", s0, s1, minf(side * 95.0, side * 220.0), maxf(side * 95.0, side * 220.0), -0.04, Color.WHITE, 12.0)
		data.solids.append([s0, s1, minf(side * 14.0, side * 60.0), maxf(side * 14.0, side * 60.0)])
		for k in 4:
			Scenery.palm(mb, world.route.at(s0 + 10.0 + k * 20.0, side * 10.4), rng)
