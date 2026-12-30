class_name Signs
## Every shop board drawn once into one texture, so hundreds of signs cost no extra draw calls.

const COLS := 2
const ROWS := 8
const CELL := Vector2i(1024, 256)
const STALLS := ["রহিম চাচার চা", "মামার টং", "বন্ধু টি স্টল"]

static var material := StandardMaterial3D.new()

## Cell of the atlas in UV space: shops first, then tea stalls.
static func uv(index: int) -> Rect2:
	return Rect2(float(index % COLS) / COLS, float(index / COLS) / ROWS, 1.0 / COLS, 1.0 / ROWS)

static func bake(host: Node) -> void:
	material.roughness = 0.6
	material.metallic_specular = 0.3
	material.texture_filter = BaseMaterial3D.TEXTURE_FILTER_LINEAR_WITH_MIPMAPS_ANISOTROPIC
	var view := SubViewport.new()
	view.size = CELL * Vector2i(COLS, ROWS)
	view.disable_3d = true
	view.render_target_update_mode = SubViewport.UPDATE_ALWAYS
	host.add_child(view)
	var font: Font = load("res://assets/font/HindSiliguri-Bold.ttf")
	var count := Scenery.SHOPS.size() + STALLS.size()
	for i in count:
		var cell := ColorRect.new()
		cell.position = Vector2(Vector2i(i % COLS, i / COLS) * CELL)
		cell.size = CELL
		view.add_child(cell)
		if i < Scenery.SHOPS.size():
			var shop: Array = Scenery.SHOPS[i]
			cell.color = Color(shop[2])
			_line(cell, font, shop[0], 104, Color("fff8e1"), 4, 150)
			_line(cell, font, shop[1], 60, Color("ffe082"), 156, 90)
		else:
			cell.color = Color("8e1b14")
			_line(cell, font, STALLS[i - Scenery.SHOPS.size()], 120, Color("fff8e1"), 30, 196)
	for k in 3:
		await host.get_tree().process_frame
	var image: Image = view.get_texture().get_image() if DisplayServer.get_name() != "headless" else null
	if image != null:
		image.generate_mipmaps()
		material.albedo_texture = ImageTexture.create_from_image(image)
	view.queue_free()

static func _line(cell: Control, font: Font, text: String, size: int, col: Color, y: int, h: int) -> void:
	var wide := font.get_string_size(text, HORIZONTAL_ALIGNMENT_LEFT, -1, size).x
	if wide > CELL.x - 40:
		size = int(size * (CELL.x - 40) / wide)
	var label := Label.new()
	label.text = text
	label.add_theme_font_override("font", font)
	label.add_theme_font_size_override("font_size", size)
	label.add_theme_color_override("font_color", col)
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.clip_text = true
	label.position = Vector2(0, y)
	label.size = Vector2(CELL.x, h)
	cell.add_child(label)
