class_name Net
extends Node
## Racing with friends on the same Wi-Fi or phone hotspot. One phone hosts, the others join it.

signal changed
signal race_started(route_id: String, distance: float)
signal failed(why: String)

const PORT := 47820
const FIND_PORT := 47821
const HELLO := "CARZ?"

var active := false
var hosting := false
var connected := false
var players := {}  # id -> {name, s, x, yaw, v, time}
var found: Array = []  # host addresses that answered
var _finder: PacketPeerUDP
var _beat := 0.0

func host() -> bool:
	close()
	var peer := ENetMultiplayerPeer.new()
	if peer.create_server(PORT, 3) != OK:
		return false
	multiplayer.multiplayer_peer = peer
	_listen()
	_finder = PacketPeerUDP.new()
	_finder.bind(FIND_PORT)
	active = true
	hosting = true
	connected = true
	players = {1: _fresh(1)}
	return true

## Asks every address on the local network whether it is hosting.
func search() -> void:
	close()
	found = []
	_finder = PacketPeerUDP.new()
	_finder.bind(0)
	_finder.set_broadcast_enabled(true)
	for ip in addresses():
		var base := ip.substr(0, ip.rfind(".") + 1)
		for i in range(1, 256):
			_finder.set_dest_address(base + str(i), FIND_PORT)
			_finder.put_packet(HELLO.to_ascii_buffer())

func join(address: String) -> void:
	close()
	var peer := ENetMultiplayerPeer.new()
	if peer.create_client(address, PORT) != OK:
		failed.emit(address)
		return
	multiplayer.multiplayer_peer = peer
	_listen()
	active = true

static func addresses() -> PackedStringArray:
	var out := PackedStringArray()
	for ip in IP.get_local_addresses():
		if ip.begins_with("192.168.") or ip.begins_with("10.") or (ip.begins_with("172.") and int(ip.get_slice(".", 1)) in range(16, 32)):
			out.append(ip)
	return out

func _listen() -> void:
	if multiplayer.peer_connected.is_connected(_joined):
		return
	multiplayer.peer_connected.connect(_joined)
	multiplayer.peer_disconnected.connect(_left)
	multiplayer.connected_to_server.connect(func():
		connected = true
		players[multiplayer.get_unique_id()] = _fresh(multiplayer.get_unique_id())
		changed.emit())
	multiplayer.connection_failed.connect(_lost)
	multiplayer.server_disconnected.connect(_lost)

func _fresh(id: int) -> Dictionary:
	return {"name": "Player %d" % (1 if id == 1 else id % 90 + 10), "s": 60.0, "x": 2.0, "yaw": 0.0, "v": 0.0, "time": -1.0}

func _joined(id: int) -> void:
	players[id] = _fresh(id)
	changed.emit()

func _left(id: int) -> void:
	players.erase(id)
	changed.emit()

func _lost() -> void:
	close()
	failed.emit("")

func close() -> void:
	if _finder != null:
		_finder.close()
		_finder = null
	if active:
		multiplayer.multiplayer_peer.close()
		multiplayer.multiplayer_peer = OfflineMultiplayerPeer.new()
	active = false
	hosting = false
	connected = false
	players = {}

func start_race(route_id: String, distance: float) -> void:
	_start.rpc(route_id, distance)

@rpc("authority", "call_local", "reliable")
func _start(route_id: String, distance: float) -> void:
	for p in players.values():
		p.time = -1.0
		p.s = 60.0
	race_started.emit(route_id, distance)

## Shares where this player's car is, twenty times a second.
func report(delta: float, s: float, x: float, yaw: float, v: float) -> void:
	_beat += delta
	if connected and _beat >= 0.05:
		_beat = 0.0
		_state.rpc(s, x, yaw, v)

@rpc("any_peer", "unreliable_ordered")
func _state(s: float, x: float, yaw: float, v: float) -> void:
	var id := multiplayer.get_remote_sender_id()
	if not players.has(id):
		players[id] = _fresh(id)
	var p: Dictionary = players[id]
	p.s = s
	p.x = x
	p.yaw = yaw
	p.v = v

func finished(time: float) -> void:
	if connected:
		_finished.rpc(time)

@rpc("any_peer", "call_local", "reliable")
func _finished(time: float) -> void:
	var id := multiplayer.get_remote_sender_id()
	if players.has(id):
		players[id].time = time
		changed.emit()

func _process(_delta: float) -> void:
	if _finder == null:
		return
	while _finder.get_available_packet_count() > 0:
		var text := _finder.get_packet().get_string_from_ascii()
		var ip := _finder.get_packet_ip()
		if hosting and text == HELLO:
			_finder.set_dest_address(ip, _finder.get_packet_port())
			_finder.put_packet("CARZ!".to_ascii_buffer())
		elif not hosting and text == "CARZ!" and not found.has(ip):
			found.append(ip)
			changed.emit()
