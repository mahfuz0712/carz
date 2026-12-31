class_name UI
extends CanvasLayer
## HUD, touch buttons and menus.

signal action(name: String)

var font: Font = load("res://assets/font/HindSiliguri-SemiBold.ttf")
var bold: Font = load("res://assets/font/HindSiliguri-Bold.ttf")
var root := Control.new()
var hud := Control.new()
var panel: Control = null
var pads := {}  # name -> Button
var touches := {}
var speed_label: Label
var trip_label: Label
var trip_bar: ProgressBar
var info_label: Label
var toast_label: Label
var nitro_bar: ProgressBar
var _toast_until := 0.0
var fps_label: Label
var map: MiniMap
var big_label: Label
var place_label: Label
var field: LineEdit

func _ready() -> void:
	var theme := Theme.new()
	theme.default_font = font
	theme.default_font_size = 26
	for state in ["normal", "hover", "pressed", "focus", "disabled"]:
		var box := _box(Color(0.06, 0.08, 0.11, 0.78) if state != "pressed" else Color(0.9, 0.45, 0.1, 0.9), 14)
		if state == "hover":
			box.bg_color = Color(0.14, 0.18, 0.24, 0.9)
		if state == "focus":
			box.bg_color = Color.TRANSPARENT
			box.border_color = Color(1, 0.7, 0.2)
			box.set_border_width_all(3)
		theme.set_stylebox(state, "Button", box)
	theme.set_stylebox("panel", "PanelContainer", _box(Color(0.04, 0.05, 0.08, 0.86), 22))
	theme.set_stylebox("background", "ProgressBar", _box(Color(0, 0, 0, 0.5), 5))
	theme.set_stylebox("fill", "ProgressBar", _box(Color(1, 0.62, 0.12), 5))
	root.theme = theme
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)
	hud.set_anchors_preset(Control.PRESET_FULL_RECT)
	hud.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(hud)
	_build_hud()
	relabel()

func _box(col: Color, radius: int) -> StyleBoxFlat:
	var b := StyleBoxFlat.new()
	b.bg_color = col
	b.set_corner_radius_all(radius)
	b.set_content_margin_all(10)
	return b

func _label(parent: Control, size: int, preset: Control.LayoutPreset, pos: Vector2, dim: Vector2, align := HORIZONTAL_ALIGNMENT_CENTER) -> Label:
	var l := Label.new()
	l.add_theme_font_override("font", bold)
	l.add_theme_font_size_override("font_size", size)
	l.add_theme_constant_override("outline_size", 6)
	l.add_theme_color_override("font_outline_color", Color(0, 0, 0, 0.7))
	l.horizontal_alignment = align
	_place(l, preset, pos, dim)
	l.mouse_filter = Control.MOUSE_FILTER_IGNORE
	parent.add_child(l)
	return l

func _place(c: Control, preset: Control.LayoutPreset, pos: Vector2, dim: Vector2) -> void:
	c.set_anchors_preset(preset)
	c.offset_left = pos.x
	c.offset_top = pos.y
	c.offset_right = pos.x + dim.x
	c.offset_bottom = pos.y + dim.y

func _pad(name: String, text: String, preset: Control.LayoutPreset, pos: Vector2, dim: Vector2, round := true) -> void:
	var p := Button.new()
	p.text = text
	p.mouse_filter = Control.MOUSE_FILTER_IGNORE
	p.focus_mode = Control.FOCUS_NONE
	p.add_theme_font_size_override("font_size", 34)
	var box := _box(Color(0.05, 0.07, 0.1, 0.45), int(dim.y * 0.5) if round else 14)
	box.border_color = Color(1, 1, 1, 0.55)
	box.set_border_width_all(2)
	p.add_theme_stylebox_override("normal", box)
	_place(p, preset, pos, dim)
	hud.add_child(p)
	pads[name] = p

func _build_hud() -> void:
	_pad("left", "◀", Control.PRESET_BOTTOM_LEFT, Vector2(30, -170), Vector2(140, 140))
	_pad("right", "▶", Control.PRESET_BOTTOM_LEFT, Vector2(195, -170), Vector2(140, 140))
	_pad("gas", "", Control.PRESET_BOTTOM_RIGHT, Vector2(-170, -180), Vector2(140, 150))
	_pad("brake", "", Control.PRESET_BOTTOM_RIGHT, Vector2(-320, -150), Vector2(130, 120))
	_pad("nitro", "", Control.PRESET_BOTTOM_RIGHT, Vector2(-165, -315), Vector2(120, 110))
	_pad("horn", "", Control.PRESET_TOP_LEFT, Vector2(28, 128), Vector2(96, 82))
	_pad("camera", "", Control.PRESET_TOP_RIGHT, Vector2(-215, 20), Vector2(96, 62), false)
	_pad("pause", "II", Control.PRESET_TOP_RIGHT, Vector2(-105, 20), Vector2(80, 62), false)
	speed_label = _label(hud, 52, Control.PRESET_CENTER_BOTTOM, Vector2(-150, -112), Vector2(300, 70))
	nitro_bar = ProgressBar.new()
	nitro_bar.show_percentage = false
	nitro_bar.max_value = 1.0
	_place(nitro_bar, Control.PRESET_CENTER_BOTTOM, Vector2(-110, -34), Vector2(220, 14))
	hud.add_child(nitro_bar)
	trip_label = _label(hud, 27, Control.PRESET_CENTER_TOP, Vector2(-280, 10), Vector2(560, 40))
	trip_bar = ProgressBar.new()
	trip_bar.show_percentage = false
	trip_bar.max_value = 1.0
	_place(trip_bar, Control.PRESET_CENTER_TOP, Vector2(-200, 56), Vector2(400, 12))
	hud.add_child(trip_bar)
	info_label = _label(hud, 25, Control.PRESET_TOP_LEFT, Vector2(28, 16), Vector2(320, 80), HORIZONTAL_ALIGNMENT_LEFT)
	toast_label = _label(root, 40, Control.PRESET_CENTER_TOP, Vector2(-500, 100), Vector2(1000, 120))
	_pad("song", "♫", Control.PRESET_TOP_RIGHT, Vector2(-310, 20), Vector2(85, 62), false)
	for n in ["gas", "brake", "nitro", "horn", "camera"]:
		pads[n].add_child(HudIcon.new(n))
	map = MiniMap.new()
	_place(map, Control.PRESET_TOP_LEFT, Vector2(28, 220), Vector2(178, 178))
	hud.add_child(map)
	_pad("pay", "", Control.PRESET_CENTER, Vector2(-160, 20), Vector2(320, 90), false)
	pads.pay.visible = false
	fps_label = _label(hud, 20, Control.PRESET_TOP_LEFT, Vector2(28, 96), Vector2(200, 30), HORIZONTAL_ALIGNMENT_LEFT)
	place_label = _label(hud, 34, Control.PRESET_TOP_RIGHT, Vector2(-380, 96), Vector2(350, 90), HORIZONTAL_ALIGNMENT_RIGHT)
	big_label = _label(hud, 130, Control.PRESET_CENTER, Vector2(-400, -170), Vector2(800, 200))

## Puts the HUD buttons in the chosen language.
func relabel() -> void:
	pass

func toast(text: String, seconds := 3.0) -> void:
	toast_label.text = text
	_toast_until = Time.get_ticks_msec() / 1000.0 + seconds

func _process(_delta: float) -> void:
	if toast_label.text != "" and Time.get_ticks_msec() / 1000.0 > _toast_until:
		toast_label.text = ""

func pressed(name: String) -> bool:
	if not hud.visible or panel != null or not pads[name].visible:
		return false
	var rect: Rect2 = pads[name].get_global_rect().grow(8)
	for p in touches.values():
		if rect.has_point(p):
			return true
	return false

func _input(event: InputEvent) -> void:
	if event is InputEventScreenTouch:
		if event.pressed:
			touches[event.index] = event.position
			if hud.visible and panel == null:
				for n in ["camera", "pause", "horn", "song", "pay"]:
					if pads[n].visible and pads[n].get_global_rect().has_point(event.position):
						action.emit(n)
		else:
			touches.erase(event.index)
	elif event is InputEventScreenDrag:
		touches[event.index] = event.position

func close() -> void:
	if panel != null:
		panel.queue_free()
		panel = null

## A card with a title, rows of [text, action, enabled] and optionally a text field.
func card(title: String, rows: Array, side := false, note := "", hint := "", right := false) -> void:
	close()
	field = null
	var holder := Control.new()
	holder.set_anchors_preset(Control.PRESET_FULL_RECT)
	holder.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(holder)
	panel = holder
	var box := PanelContainer.new()
	if right:
		_place(box, Control.PRESET_RIGHT_WIDE, Vector2(-490, 20), Vector2(460, -40))
	elif side:
		_place(box, Control.PRESET_LEFT_WIDE, Vector2(30, 20), Vector2(460, -40))
	else:
		_place(box, Control.PRESET_CENTER, Vector2(-270, -265), Vector2(540, 530))
	holder.add_child(box)
	var column := VBoxContainer.new()
	column.add_theme_constant_override("separation", 9)
	box.add_child(column)
	var head := Label.new()
	head.text = title
	head.add_theme_font_override("font", bold)
	head.add_theme_font_size_override("font_size", 40)
	head.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	column.add_child(head)
	if note != "":
		var l := Label.new()
		l.text = note
		l.add_theme_font_size_override("font_size", 22)
		l.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
		l.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
		column.add_child(l)
	if hint != "":
		field = LineEdit.new()
		field.placeholder_text = hint
		field.alignment = HORIZONTAL_ALIGNMENT_CENTER
		field.virtual_keyboard_type = LineEdit.KEYBOARD_TYPE_NUMBER_DECIMAL
		field.custom_minimum_size = Vector2(0, 56)
		column.add_child(field)
	var scroll := ScrollContainer.new()
	scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
	scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
	scroll.scroll_deadzone = 14
	column.add_child(scroll)
	var list := VBoxContainer.new()
	list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	list.add_theme_constant_override("separation", 9)
	scroll.add_child(list)
	for row in rows:
		var b := Button.new()
		b.text = row[0]
		b.disabled = row.size() > 2 and not row[2]
		b.custom_minimum_size = Vector2(0, 52)
		b.mouse_filter = Control.MOUSE_FILTER_PASS  # or a swipe that starts on a button cannot scroll
		var what: String = row[1]
		b.pressed.connect(func(): action.emit(what))
		list.add_child(b)
