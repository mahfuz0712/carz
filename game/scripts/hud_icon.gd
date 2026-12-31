class_name HudIcon
extends Control
## A picture drawn on a touch button, in place of a word.

var kind := ""

func _init(which: String) -> void:
	kind = which
	mouse_filter = Control.MOUSE_FILTER_IGNORE
	set_anchors_preset(Control.PRESET_FULL_RECT)

func _draw() -> void:
	# Everything is laid out in a 100x100 square centred on the button.
	var k := minf(size.x, size.y) / 100.0 * 0.9
	draw_set_transform(size * 0.5 - Vector2(50, 50) * k, 0.0, Vector2(k, k))
	var white := Color(1, 1, 1, 0.95)
	match kind:
		"horn":
			_poly([18, 40, 34, 40, 58, 22, 58, 78, 34, 60, 18, 60], white)
			for r in [12.0, 22.0, 32.0]:
				draw_arc(Vector2(56, 50), r, -0.8, 0.8, 14, white, 5.0, true)
		"camera":
			draw_rect(Rect2(14, 32, 72, 46), white, false, 6.0)
			_poly([34, 32, 40, 20, 60, 20, 66, 32], white)
			draw_arc(Vector2(50, 55), 14.0, 0.0, TAU, 24, white, 6.0, true)
		"gas":
			# go faster: two chevrons pointing up
			for y in [0.0, 30.0]:
				draw_polyline(PackedVector2Array([Vector2(22, 50 + y), Vector2(50, 22 + y), Vector2(78, 50 + y)]), Color("4cd964"), 13.0, true)
		"brake":
			# the dashboard's brake lamp
			var red := Color("ff4d42")
			draw_arc(Vector2(50, 50), 26.0, 0.0, TAU, 32, red, 7.0, true)
			for from in [-0.7, PI - 0.7]:
				draw_arc(Vector2(50, 50), 39.0, from, from + 1.4, 16, red, 7.0, true)
			draw_line(Vector2(50, 36), Vector2(50, 54), red, 8.0)
			draw_circle(Vector2(50, 64), 4.5, red)
		"nitro":
			_poly([52, 6, 70, 38, 76, 60, 68, 80, 50, 92, 32, 80, 24, 60, 32, 40, 40, 54, 44, 30], Color("35c5ff"))
			_poly([50, 48, 62, 68, 58, 80, 50, 86, 42, 80, 38, 68], white)

func _poly(flat: Array, col: Color) -> void:
	var points := PackedVector2Array()
	for i in range(0, flat.size(), 2):
		points.append(Vector2(flat[i], flat[i + 1]))
	draw_colored_polygon(points, col)
