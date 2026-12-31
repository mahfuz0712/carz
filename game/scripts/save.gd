extends Node
## Progress and settings. On first start it imports what the older app saved.

const PATH := "user://carz.cfg"
const DEFAULTS := {
	"coins": 0, "driving": 0.0, "owned": ["vector"], "unlocked": 1, "car": "vector", "arrivals": 0, "visited": ["dhaka"],
	"city": "dhaka", "language": "bn", "time": "DAY", "music": true, "effects": true, "autoThrottle": true, "controls": "BUTTONS", "tilt": 1.0,
	"track": 0, "batterySaver": false, "camera": 0, "quality": "high", "fps": 60, "showFps": false, "career": 0, "paints": {},
	"fuel": {}, "tyres": {}, "lights": {}, "lights_owned": {},
}
var values := {}
var _dirty := false

func _ready() -> void:
	values = DEFAULTS.duplicate(true)
	var cfg := ConfigFile.new()
	if cfg.load(PATH) == OK:
		for k in DEFAULTS:
			values[k] = cfg.get_value("carz", k, DEFAULTS[k])
	else:
		var old := OS.get_user_data_dir().path_join("../shared_prefs/carz.xml").simplify_path()
		if FileAccess.file_exists(old):
			import_xml(FileAccess.get_file_as_bytes(old))
			_dirty = true
			flush()

func import_xml(bytes: PackedByteArray) -> void:
	var xml := XMLParser.new()
	if xml.open_buffer(bytes) != OK:
		return
	var key := ""
	var tag := ""
	var list: Array = []
	while xml.read() == OK:
		match xml.get_node_type():
			XMLParser.NODE_ELEMENT:
				tag = xml.get_node_name()
				if tag == "set":
					key = xml.get_named_attribute_value_safe("name")
					list = []
				elif tag != "map":
					var name := xml.get_named_attribute_value_safe("name")
					if name != "":
						key = name
					var raw := xml.get_named_attribute_value_safe("value")
					if DEFAULTS.has(key) and raw != "":
						match tag:
							"int", "long": values[key] = int(raw)
							"float": values[key] = float(raw)
							"boolean": values[key] = raw == "true"
			XMLParser.NODE_TEXT:
				var text := xml.get_node_data().strip_edges()
				if text == "":
					continue
				if tag == "string":
					if key == "owned":
						list.append(text)
					elif DEFAULTS.has(key) and DEFAULTS[key] is String:
						values[key] = text
			XMLParser.NODE_ELEMENT_END:
				if xml.get_node_name() == "set" and key == "owned" and not list.is_empty():
					values["owned"] = list
					key = ""

func get_v(key: String):
	return values[key]

func set_v(key: String, v) -> void:
	values[key] = v
	_dirty = true

## Fuel or tyre life left in a car, 0..1.
func wear(kind: String, car: String) -> float:
	return values[kind].get(car, 1.0)

func set_wear(kind: String, car: String, v: float) -> void:
	var all: Dictionary = values[kind].duplicate()
	all[car] = clampf(v, 0.0, 1.0)
	set_v(kind, all)

func level() -> int:
	return maxi(int(values.unlocked), 1 + int(values.arrivals) + int(float(values.driving) / 300.0))

func flush() -> void:
	if not _dirty:
		return
	var cfg := ConfigFile.new()
	for k in values:
		cfg.set_value("carz", k, values[k])
	cfg.save(PATH)
	_dirty = false

func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_WM_CLOSE_REQUEST:
		flush()
