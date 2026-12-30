class_name Loading
extends CanvasLayer
## What the player sees while the world is built.

var _bar := ProgressBar.new()
var _text := Label.new()

func _init() -> void:
	layer = 10
	var back := ColorRect.new()
	back.color = Color("0b1020")
	back.set_anchors_preset(Control.PRESET_FULL_RECT)
	add_child(back)
	var column := VBoxContainer.new()
	column.set_anchors_preset(Control.PRESET_CENTER)
	column.position = Vector2(-220, -200)
	column.size = Vector2(440, 400)
	column.add_theme_constant_override("separation", 16)
	back.add_child(column)
	var logo := TextureRect.new()
	logo.texture = load("res://icon.png")
	logo.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
	logo.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	logo.custom_minimum_size = Vector2(440, 270)
	column.add_child(logo)
	_bar.show_percentage = false
	_bar.max_value = 1.0
	_bar.custom_minimum_size = Vector2(440, 14)
	column.add_child(_bar)
	_text.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_text.add_theme_font_override("font", load("res://assets/font/HindSiliguri-SemiBold.ttf"))
	_text.add_theme_font_size_override("font_size", 24)
	column.add_child(_text)

## Shows the step, and lets it reach the screen before the work starts.
func step(part: float, what: String) -> void:
	_bar.value = part
	_text.text = what + "…"
	print("loading: ", part, " at ", Time.get_ticks_msec(), " ms")
	await get_tree().process_frame
	await get_tree().process_frame
