extends Node3D
const SKIN="f2ad83"
const HAIR="492536"
const TOP="12847f"
const PANTS="263556"
var items=[]
var stains=[]
var limbs=[]
var body=Node3D.new()
var mop
var pad
var clock=0.0
var active=false
var status=Label.new()
var cam=Camera3D.new()
var top=false
var phase=0
var entry=LineEdit.new()
var android_host
var hear=Label.new()
var transcript=Label.new()
var model_btn=Button.new()
var start_btn=Button.new()
var finish_btn=Button.new()
var scroll=ScrollContainer.new()
var poll_time=0.0
var manual=false
var torso=Node3D.new()
var duration=15.0
func shape(parent,p,s,c,round_shape=false):
	var n=MeshInstance3D.new()
	n.mesh=SphereMesh.new() if round_shape else BoxMesh.new()
	var mat=StandardMaterial3D.new()
	mat.albedo_color=Color(c)
	mat.roughness=0.85
	n.material_override=mat
	parent.add_child(n)
	n.position=p
	n.scale=s
	items.append(n)
	return n
func ball(p,s,c):
	return shape(body,p,s,c,true)
func box(p,s,c):
	return shape(self,p,s,c)
func rod(n,a,b,w):
	var y=(b-a).normalized()
	var x=y.cross(Vector3.FORWARD).normalized()
	n.transform=Transform3D(Basis(x*w,b-a,x.cross(y)*w),(a+b)/2)
func _ready():
	var env=Environment.new()
	env.background_mode=Environment.BG_COLOR
	env.background_color=Color("f2e9df")
	env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
	env.ambient_light_color=Color.WHITE
	env.ambient_light_energy=0.65
	cam.environment=env
	add_child(cam)
	cam.projection=Camera3D.PROJECTION_ORTHOGONAL
	var sun=DirectionalLight3D.new()
	add_child(sun)
	sun.rotation_degrees=Vector3(-55,-30,0)
	sun.light_energy=0.76
	sun.shadow_enabled=true
	box(Vector3(0,-0.13,0),Vector3(5.1,0.2,4.7),"916648")
	for i in 16:
		box(Vector3(0,-0.03,(i-7.5)*0.29),Vector3(5,0.06,0.284),["e6bc8e","edc89f","e9c197"][i%3])
	box(Vector3(0,1.45,-2.33),Vector3(5,2.9,0.1),"9fc5bb")
	box(Vector3(-2.49,1.45,0),Vector3(0.1,2.9,4.7),"d4e4d7")
	for x in [-1.75,-0.92,-0.09,0.74]:
		box(Vector3(x,0.46,-1.95),Vector3(0.81,0.92,0.6),"286162")
		box(Vector3(x,0.76,-1.63),Vector3(0.27,0.045,0.04),"ffbf64")
	box(Vector3(-0.5,0.96,-1.95),Vector3(3.42,0.09,0.72),"fff2df")
	box(Vector3(-0.48,1.96,-2.24),Vector3(2.12,1.32,0.08),"fff6e8")
	for x in [-0.97,0.01]:
		box(Vector3(x,1.96,-2.19),Vector3(0.91,1.15,0.04),"87d6ec")
	box(Vector3(-1.8,1.15,-1.95),Vector3(0.3,0.3,0.3),"c96346")
	for i in 5:
		shape(self,Vector3(-1.8+0.08*(i-2),1.42,-1.95),Vector3(0.17,0.53,0.18),"357e50",true).rotation.z=(2-i)*0.45
	add_child(body)
	ball(Vector3(0,0.87,0),Vector3(0.46,0.36,0.35),PANTS)
	ball(Vector3(0,1.18,0),Vector3(0.52,0.72,0.38),TOP)
	ball(Vector3(0,1.52,0),Vector3(0.19,0.3,0.18),SKIN)
	ball(Vector3(0,1.77,-0.065),Vector3(0.55,0.61,0.51),HAIR)
	ball(Vector3(0,2.05,-0.17),Vector3(0.34,0.34,0.34),HAIR)
	ball(Vector3(0,1.73,0.06),Vector3(0.46,0.49,0.44),SKIN)
	ball(Vector3(-0.1,1.94,0.15),Vector3(0.37,0.17,0.23),HAIR).rotation.z=0.36
	ball(Vector3(0,1.63,0.268),Vector3(0.085,0.022,0.02),"96383c")
	for mesh in body.get_children():
		body.remove_child(mesh)
		torso.add_child(mesh)
	body.add_child(torso)
	for side in [-1,1]:
		shape(torso,Vector3(side*0.095,1.76,0.26),Vector3(0.042,0.065,0.038),HAIR,true)
		var parts=[]
		for c in [PANTS,PANTS,"fff3d5",TOP,SKIN,SKIN]:
			parts.append(ball(Vector3.ZERO,Vector3.ONE,c))
		limbs.append(parts)
	mop=box(Vector3.ZERO,Vector3.ONE,"40616d")
	pad=box(Vector3.ZERO,Vector3(0.55,0.09,0.32),"0a9099")
	for j in 3:
		for i in 5:
			stains.append(shape(self,Vector3((i-2)*0.71,0.009,j*1.08-0.53),Vector3(0.26,0.016,0.19),"976342",true))
	var ui=VBoxContainer.new()
	add_child(ui)
	ui.position=Vector2(32,42)
	ui.add_theme_constant_override("separation",12)
	status.add_theme_font_size_override("font_size",32)
	status.add_theme_color_override("font_color",Color("164043"))
	ui.add_child(status)
	var row=HBoxContainer.new()
	ui.add_child(row)
	for t in ["Швабра","Руками","Стоп","Камера"]:
		var b=Button.new()
		b.text=t
		b.custom_minimum_size=Vector2(158,76)
		b.add_theme_font_size_override("font_size",25)
		row.add_child(b)
		b.pressed.connect(command.bind(t))
	var input_row=HBoxContainer.new()
	ui.add_child(input_row)
	entry.placeholder_text="Твоя команда"
	entry.custom_minimum_size=Vector2(458,66)
	entry.add_theme_font_size_override("font_size",22)
	entry.virtual_keyboard_enabled=true
	entry.text_submitted.connect(submit)
	input_row.add_child(entry)
	var send=Button.new()
	send.text="Выполнить"
	send.add_theme_font_size_override("font_size",24)
	send.custom_minimum_size=Vector2(170,62)
	send.pressed.connect(func(): submit(entry.text))
	input_row.add_child(send)
	if Engine.has_singleton("AndroidRuntime"):
		android_host=Engine.get_singleton("AndroidRuntime").getActivity()
		var panel=VBoxContainer.new()
		panel.position=Vector2(30,1024)
		panel.add_theme_constant_override("separation",10)
		add_child(panel)
		hear.add_theme_font_size_override("font_size",26)
		hear.add_theme_color_override("font_color",Color("164043"))
		panel.add_child(hear)
		panel.add_child(scroll)
		scroll.custom_minimum_size=Vector2(650,114)
		scroll.horizontal_scroll_mode=ScrollContainer.SCROLL_MODE_DISABLED
		scroll.add_child(transcript)
		transcript.custom_minimum_size=Vector2(624,0)
		transcript.autowrap_mode=TextServer.AUTOWRAP_WORD_SMART
		transcript.add_theme_font_size_override("font_size",24)
		transcript.add_theme_color_override("font_color",Color("263556"))
		var line=HBoxContainer.new()
		panel.add_child(line)
		var cut=Button.new()
		for btn in [start_btn,cut,finish_btn]:
			line.add_child(btn)
			btn.custom_minimum_size=Vector2(210,72)
			btn.add_theme_font_size_override("font_size",22)
		start_btn.text="Начать разговор"
		cut.text="Перебить"
		finish_btn.text="Завершить"
		start_btn.pressed.connect(func(): android_host.startTalk())
		cut.pressed.connect(func(): android_host.interruptTalk())
		finish_btn.pressed.connect(func(): android_host.stopTalk())
		model_btn.custom_minimum_size=Vector2(650,65)
		model_btn.add_theme_font_size_override("font_size",24)
		panel.add_child(model_btn)
		model_btn.pressed.connect(func(): android_host.downloadModel())
	else:
		for unused in [hear,transcript,model_btn,start_btn,finish_btn,scroll]: unused.free()
	pose()
	print("LIYA_SCENE_READY voice=",android_host!=null)
	if "--test" in OS.get_cmdline_user_args():
		call_deferred("test")
func submit(s):
	entry.release_focus()
	if android_host!=null:
		if str(s).strip_edges().is_empty(): return
		var handled=command(s)
		var response=""
		if handled:
			if "камер" in str(s).to_lower(): response="Сменила ракурс."
			elif not active: response="Остановилась."
			elif manual: response="Мою пол руками."
			else: response="Мою пол шваброй."
		entry.clear()
		android_host.respond(str(s),response)
		return
	if command(s):
		entry.clear()
	else:
		entry.text=s
		entry.select_all()
		entry.grab_focus()
		status.text="Попробуй «Помой полы руками»"
func command(s):
	var q=str(s).to_lower()
	for punctuation in [",",".","!","?","—",":"]:
		q=q.replace(punctuation," ")
	q=" ".join(q.split(" ",false)).trim_prefix("лия ").trim_prefix("пожалуйста ").trim_suffix(" пожалуйста")
	if q in ["камера","смени камеру"]:
		top=not top
	elif q in ["стоп","остановись","пауза"]:
		active=false
	elif q in ["продолжи","продолжай"]:
		if clock<=0 or clock>=duration: return false
		active=true
	else:
		var next_mode=q in ["руками","помой руками","помой полы руками","помой пол руками","вымой пол руками","вымой полы руками","протри пол тряпкой"]
		if not next_mode and q not in ["помой полы","помой пол","швабра","помой полы шваброй","помой пол шваброй"]: return false
		if manual!=next_mode or clock>=duration:
			manual=next_mode
			duration=21.0 if manual else 15.0
			clock=0
			for n in stains: n.visible=true
		active=true
	pose()
	return true
func _process(dt):
	if android_host!=null:
		poll_time-=dt
		if poll_time<=0:
			poll_time=0.12
			hear.text=android_host.voiceState()
			var message=android_host.subtitle()
			if transcript.text!=message:
				transcript.text=message
				scroll.scroll_vertical=0
			model_btn.text=android_host.modelState()
			start_btn.disabled=android_host.talking()
			var phrase=android_host.readPhrase()
			if phrase!=null and phrase!="":
				submit(str(phrase))
	dt=minf(dt,0.25)
	advance(dt)
func advance(dt):
	if active:
		if dt>0.075:
			var count=ceili(dt/0.05)
			for k in count: advance(dt/count)
			return
		clock=minf(clock+dt,duration)
		if clock>=duration: active=false
		pose()
func pose():
	mop.visible=not manual
	if manual:
		scrub()
		return
	torso.transform=Transform3D.IDENTITY
	pad.scale=Vector3(0.55,0.09,0.32)
	pad.material_override.albedo_color=Color("0a9099")
	var t=clock
	var p=Vector3(1.6,0,-1.17)
	var direction=-1
	var sweep=0.0
	var walk=1.0
	if t<2:
		p.x=1.6-1.6*t
		phase=0
	else:
		var j=mini(2,int((t-2)/4.5))
		var a=t-2-j*4.5
		direction=1 if j%2==0 else -1
		p.x=direction*(clampf(a/4,0,1)*3.2-1.6)
		p.z+=j*1.08+maxf(0,a-4)*2.16
		sweep=sin((t-2)*TAU*1.5)*0.39
		phase=j+1
		if t>=15:
			phase=4
			walk=0
	body.position=p
	var step=sin(t*TAU*1.5)*walk
	var foot=Vector3(-1.6,0.055,-0.53) if t<2 else p+Vector3(0,0.055,0.64+sweep)
	pad.position=foot
	var grip=foot+Vector3(0,1.45,-0.53-sweep*0.6)
	rod(mop,foot,grip,0.047)
	for i in 2:
		var l=limbs[i]
		var d=i*2-1
		var hip=Vector3(d*0.115,0.87,0)
		var ankle=Vector3(d*0.14+direction*d*step*0.115,0.087+maxf(0,d*cos(t*TAU*1.5))*0.1*walk,0)
		var knee=(ankle+hip)*0.5+Vector3(0,0,ankle.y*0.7)
		rod(l[0],hip,knee,0.22)
		rod(l[1],knee,ankle,0.17)
		l[2].position=ankle+Vector3(0,0,0.05)
		l[2].scale=Vector3(0.19,0.16,0.32)
		var shoulder=Vector3(d*0.215,1.36,0)
		var hand=foot.lerp(grip,0.73+i*0.19)-p
		if t<2: hand=Vector3(d*0.3,0.81,step*d*0.1).lerp(hand,smoothstep(1.75,2,t))
		var elbow=(shoulder+hand)*0.5+Vector3(d*0.17,-0.14,0)
		rod(l[3],shoulder,elbow,0.18)
		rod(l[4],elbow,hand,0.13)
		l[5].position=hand
		l[5].scale=Vector3.ONE*0.14
	if t>=2:
		for n in stains:
			if abs(n.position.x-foot.x)<0.32 and abs(n.position.z-foot.z)<0.26: n.visible=false
	cam.size=13.8 if top else 14.5
	var focus=Vector3(p.x*0.13,0.8,0)
	cam.position=focus+(Vector3(0,9,0.1) if top else Vector3(4,5.9,9))
	cam.look_at(focus)
	status.text=["Иду за шваброй","Мою пол  ·  1 / 3","Мою пол  ·  2 / 3","Мою пол  ·  3 / 3","Уборка завершена"][phase] if active or phase==4 else "Лия  ·  Пауза"
func scrub():
	var t=clock
	var kneel=smoothstep(0.2,1.9,t)*(1.0-smoothstep(19.4,21,t))
	var tick=clampf(t-2,0,16.99999)
	var row=mini(2,int(tick/6))
	var local=tick-row*6
	var col=mini(4,int(local))
	var a=local-col
	var direction=1 if row%2==0 else -1
	var shift=smoothstep(0.58,1,a) if col<4 else 0.0
	var x=direction*(col+shift-2)*0.71
	var z=-0.53+1.08*(row+smoothstep(5,6,local))
	var moving=sin(PI*shift)+sin(PI*smoothstep(5,6,local))
	var p=Vector3(x-0.31,0,z-0.77)
	body.position=p
	var wipe=sin(minf(1,a)*TAU*2)*0.155
	var hip=Vector3(0,0.87-0.39*kneel,0)
	torso.rotation.x=kneel*(1.32+0.06*wipe)
	torso.position=hip-torso.basis*Vector3(0,0.87,0)
	for i in 2:
		var d=i*2-1
		var l=limbs[i]
		var h=hip+Vector3(d*0.115,0,0)
		var knee=Vector3(d*0.15,0.46,0.0).lerp(Vector3(d*0.15,0.11+moving*(0.04+0.035*d),0.16),kneel)
		knee.z+=0.22*sin(kneel*PI)
		var ankle=Vector3(d*0.15,0.095,-0.23*kneel)
		rod(l[0],h,knee,0.22)
		rod(l[1],knee,ankle,0.175)
		l[2].position=ankle+Vector3(0,0,0.05-0.14*kneel)
		l[2].scale=Vector3(0.19,0.16,0.3)
		var shoulder=torso.transform*Vector3(d*0.215,1.36,0)
		var target=Vector3(-0.28,0.068,0.53) if i==0 else Vector3(0.31+wipe,0.102,0.77+0.07*sin(a*TAU*4))
		var hand=Vector3(d*0.32,0.78,0.12).lerp(target,kneel)
		var mid=(shoulder+hand)*0.5
		var bend=sqrt(maxf(0.0025,0.346*0.346-mid.distance_squared_to(hand)))
		var elbow=mid+Vector3(d,0,-0.65).slide((hand-shoulder).normalized()).normalized()*bend
		rod(l[3],shoulder,elbow,0.18)
		rod(l[4],elbow,hand,0.135)
		l[5].position=hand
		l[5].scale=Vector3(0.15,0.125,0.18)
		if i==1: pad.position=p+hand-Vector3(0,0.075,0)
	pad.scale=Vector3(0.34,0.05,0.245)
	pad.material_override.albedo_color=Color("ff7040")
	if t>=2 and a>=0.49 and a<=0.6:
		for n in stains:
			if n.position.distance_to(pad.position)<0.21: n.visible=false
	phase=0 if t<2 else row+1
	if t>=duration: phase=4
	cam.size=13.8 if top else 14.5
	var focus=Vector3(p.x*0.13,0.8,0)
	cam.position=focus+(Vector3(0,9,0.1) if top else Vector3(4,5.9,9))
	cam.look_at(focus)
	status.text=["Опускаюсь на колени","Мою руками · 1/3","Мою руками · 2/3","Мою руками · 3/3","Пол чистый"][phase] if active or phase==4 else "Лия · Пауза"
func test():
	entry.text="Лия, пожалуйста, помой руками!"
	entry.text_submitted.emit(entry.text)
	assert(manual and active and entry.text=="")
	advance(0.5)
	submit("Лия, стоп.")
	assert(not active)
	submit("не мой полы")
	assert(not active and entry.text!="")
	submit("Продолжай!")
	assert(active and manual and clock>0)
	submit("Лия, помой полы.")
	assert(not manual and clock==0)
	submit("Лия, помой полы руками")
	assert(manual and active and clock==0)
	print("Command input tests passed")
	var f=FileAccess.open("user://hands.jsonl",FileAccess.WRITE)
	for k in 421:
		if k==80:
			command("Стоп")
			var before=clock
			_process(1)
			assert(clock==before)
			command("Руками")
		var frame=[phase,cam.position.x]
		for n in items:
			if n.visible:
				var b=n.global_transform.basis
				var v=n.global_position
				frame.append([int(n.mesh is SphereMesh),n.material_override.albedo_color.to_html(false),v.x,v.y,v.z,b.x.x,b.x.y,b.x.z,b.y.x,b.y.y,b.y.z,b.z.x,b.z.y,b.z.z])
		f.store_line(JSON.stringify(frame))
		_process(0.05)
	f.close()
	for mode in ["Швабра","Руками"]:
		for fps in [15,20,30,60,90]:
			command(mode)
			assert(active and clock==0 and stains.all(func(n):return n.visible))
			for i in range(22*fps): _process(1.0/fps)
			print(mode," ",fps," remaining ",stains.filter(func(n):return n.visible).size())
			assert(phase==4 and stains.all(func(n):return not n.visible))
	get_tree().quit()
