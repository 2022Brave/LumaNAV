"""Original LumaNAV low-poly vehicle source. Run with Blender 4.x:
blender --background --python tools/blender/generate_luma_vehicle.py -- /tmp/luma_vehicle.glb
No textures, brand logos or third-party meshes. +Y is forward, +Z is up in Blender.
The JSON companion contains the same Blender mesh for screen-space native rendering.
"""
import bpy
import math
import json
import pathlib
import sys

out = pathlib.Path(sys.argv[sys.argv.index("--") + 1] if "--" in sys.argv else "luma_vehicle.glb").resolve()
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)

def material(name, color, metallic=0., roughness=.4):
    m = bpy.data.materials.new(name)
    m.diffuse_color = (*color, 1.)
    m.use_nodes = True
    shader = m.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*color, 1.)
    shader.inputs["Metallic"].default_value = metallic
    shader.inputs["Roughness"].default_value = roughness
    return m

silver = material("Brushed silver", (.64,.73,.78), .8, .3)
glass = material("Dark glass", (.027,.07,.095), .15, .22)
rubber = material("Rubber", (.024,.028,.032), 0., .85)
white = material("Headlights", (.85,.97,1.), .1, .3)
red = material("Tail lights", (.8,.035,.045), .1, .3)
cyan = material("Luma accent", (0.,.64,.82), .25, .3)

def shell(name, lower, upper, z0, z1, mat):
    assert len(lower) == len(upper)
    n = len(lower)
    verts = [(x,y,z0) for x,y in lower] + [(x,y,z1) for x,y in upper]
    faces = [tuple(reversed(range(n))),tuple(range(n,2*n))]
    faces += [(i,(i+1)%n,(i+1)%n+n,i+n) for i in range(n)]
    mesh = bpy.data.meshes.new(name)
    mesh.from_pydata(verts, [], faces)
    mesh.update()
    ob = bpy.data.objects.new(name,mesh)
    bpy.context.collection.objects.link(ob)
    ob.data.materials.append(mat)
    return ob

def box(name, center, dimensions, mat, bevel=0.):
    bpy.ops.mesh.primitive_cube_add(size=1,location=center)
    ob=bpy.context.object
    ob.name=name
    ob.dimensions=dimensions
    bpy.ops.object.transform_apply(location=False,rotation=False,scale=True)
    ob.data.materials.append(mat)
    if bevel:
        mod=ob.modifiers.new("Machined edges","BEVEL")
        mod.width=bevel
        mod.segments=1
        bpy.ops.object.modifier_apply(modifier=mod.name)
    return ob

body=[(-.75,-2.0),(.75,-2.0),(.91,-1.66),(.91,1.58),(.65,2.05),(-.65,2.05),(-.91,1.58),(-.91,-1.66)]
upper=[(x*.94,y*.97) for x,y in body]
shell("Body",body,upper,.38,.98,silver)
cab=[(-.71,-1.18),(.71,-1.18),(.76,.65),(.58,1.04),(-.58,1.04),(-.76,.65)]
roof=[(-.58,-.91),(.58,-.91),(.60,.28),(.43,.55),(-.43,.55),(-.60,.28)]
shell("Cabin",cab,roof,.98,1.59,glass)
shell("Roof",roof,[(x*.95,y*.95) for x,y in roof],1.59,1.67,silver)
for side in (-1,1):
    for y in (-1.27,1.27):
        bpy.ops.mesh.primitive_cylinder_add(vertices=12,radius=.39,depth=.23,location=(side*.86,y,.40),rotation=(0,math.pi/2,0))
        ob=bpy.context.object
        ob.name="Wheel"
        ob.data.materials.append(rubber)
    box("Front lamp",(side*.52,1.96,.84),(.35,.13,.10),white,.025)
    box("Rear lamp",(side*.52,-1.92,.84),(.36,.10,.11),red,.025)
box("Front accent",(0,2.0,.54),(.65,.08,.06),cyan,.01)
# Bound complexity before export. Count triangulated faces with evaluated mesh.
tris=0
for ob in bpy.context.scene.objects:
    if ob.type=="MESH":
        ob.data.calc_loop_triangles()
        tris += len(ob.data.loop_triangles)
assert 0 < tris <= 1200, f"Triangle budget exceeded: {tris}"
out.parent.mkdir(parents=True,exist_ok=True)
bpy.ops.export_scene.gltf(filepath=str(out),export_format="GLB",export_animations=False,export_cameras=False,export_lights=False)
# Export the actual Blender triangulation for the lightweight native icon.
# World-space vertices and original material colors, no external assets.
triangles = []
volumes = []

def convex_hull(points):
    points = sorted(set(points))
    def cross(o, a, b):
        return (a[0]-o[0])*(b[1]-o[1])-(a[1]-o[1])*(b[0]-o[0])
    def half(seq):
        result = []
        for p in seq:
            while len(result) >= 2 and cross(result[-2], result[-1], p) <= 0:
                result.pop()
            result.append(p)
        return result
    return half(points)[:-1] + half(reversed(points))[:-1]

for ob in bpy.context.scene.objects:
    if ob.type != "MESH":
        continue
    vertices = [ob.matrix_world @ v.co for v in ob.data.vertices]
    hull = convex_hull([(round(float(v.x), 5), round(float(v.y), 5)) for v in vertices])
    low = round(min(float(v.z) for v in vertices), 5)
    high = round(max(float(v.z) for v in vertices), 5)
    rgb = list(ob.data.materials[0].diffuse_color[:3]) if ob.data.materials else list(silver.diffuse_color[:3])
    if len(hull) >= 3 and high > low:
        volumes.append({"ring": hull, "base": max(0, low), "height": high,
                        "color": "#" + "".join(f"{round(math.sqrt(max(0, min(1, v)))*255):02x}" for v in rgb)})
    for tri in ob.data.loop_triangles:
        mat = ob.data.materials[tri.material_index] if ob.data.materials else silver
        color = list(mat.diffuse_color[:3])
        points = [[round(float(v), 5) for v in (ob.matrix_world @ ob.data.vertices[i].co)]
                  for i in tri.vertices]
        triangles.append([points, color])
assert len(triangles) == tris
mesh_path = out.with_suffix(".json")
assert 0 < len(volumes) <= 24 and all(3 <= len(v["ring"]) <= 32 and v["height"] > v["base"] for v in volumes)
mesh_path.write_text(json.dumps({"version": 1, "triangles": triangles, "volumes": volumes}, separators=(",", ":")), encoding="utf-8")
print(f"Exported {out} and {mesh_path}: {tris} triangles")
