class_name Songs
## The built-in tracks plus the player's own songs, copied from the phone.

const BUILT_IN := ["City Drive", "Monsoon", "Highway Rush", "Old Town"]
const DIR := "user://songs"

static func mine() -> PackedStringArray:
	if not DirAccess.dir_exists_absolute(DIR):
		return PackedStringArray()
	var files := DirAccess.get_files_at(DIR)
	files.sort()
	return files

static func count() -> int:
	return BUILT_IN.size() + mine().size()

static func title(index: int) -> String:
	if index < BUILT_IN.size():
		return BUILT_IN[index]
	return mine()[index - BUILT_IN.size()].get_basename().substr(4)

static func stream(index: int) -> AudioStream:
	if index < BUILT_IN.size():
		var built: AudioStreamOggVorbis = load("res://assets/audio/music%d.ogg" % index)
		built.loop = true
		return built
	var path := DIR.path_join(mine()[index - BUILT_IN.size()])
	match path.get_extension():
		"mp3": return AudioStreamMP3.load_from_file(path)
		"ogg": return AudioStreamOggVorbis.load_from_file(path)
	return AudioStreamWAV.load_from_file(path)

## Opens the phone's file picker; `done` gets the number of songs added, or -1 if there is no picker.
static func pick(done: Callable) -> void:
	if not DisplayServer.has_feature(DisplayServer.FEATURE_NATIVE_DIALOG_FILE):
		done.call(-1)
		return
	var filter := PackedStringArray(["*.mp3, *.ogg, *.wav ; Audio ; audio/mpeg, audio/ogg, audio/wav, audio/x-wav"])
	DisplayServer.file_dialog_show("Carz", "", "", false, DisplayServer.FILE_DIALOG_MODE_OPEN_FILES, filter,
		func(ok: bool, paths: PackedStringArray, _filter: int):
			if ok:
				done.call_deferred(add(paths)))

static func add(paths: PackedStringArray) -> int:
	DirAccess.make_dir_recursive_absolute(DIR)
	var added := 0
	for path in paths:
		var bytes := FileAccess.get_file_as_bytes(path)
		var kind := kind_of(bytes)
		if kind == "":
			continue
		var name := path.get_file().uri_decode().get_file().get_basename().validate_filename()
		var number := mine().size() + 1
		if name == "" or name.is_valid_int() or name.begins_with("audio_") or name.begins_with("msf_"):
			name = "গান %d" % number
		var file := FileAccess.open(DIR.path_join("%03d_%s.%s" % [number, name.left(40), kind]), FileAccess.WRITE)
		if file != null:
			file.store_buffer(bytes)
			added += 1
	return added

static func kind_of(bytes: PackedByteArray) -> String:
	if bytes.size() < 64:
		return ""
	var head := bytes.slice(0, 4).get_string_from_ascii()
	if head == "OggS":
		return "ogg"
	if head == "RIFF":
		return "wav"
	if head.begins_with("ID3") or (bytes[0] == 0xff and bytes[1] & 0xe0 == 0xe0):
		return "mp3"
	return ""

static func remove_all() -> void:
	for f in mine():
		DirAccess.remove_absolute(DIR.path_join(f))
