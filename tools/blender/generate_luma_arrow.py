"""Original LumaNAV navigation arrow. +Y forward, +Z up.
A symmetrical concave dart with a single restrained bevel and flat cyan face.
No external assets. The same mesh is exported for the native symbol and GL preview.
"""
import bpy
import json
import pathlib
import sys

out = pathlib.Path(sys.argv[sys.argv.index("--")+1] if "--" in sys.argv else "luma_arrow.glb").resolve()
bpy.ops.object.select_all(action="SELECT")
bpy.ops.object.delete(use_global=False)

def material(name, rgb):
    m = bpy.data.materials.new(name)
    m.diffuse_color = (*rgb, 1.0)
    m.use_nodes = True
    shader = m.node_tree.nodes.get("Principled BSDF")
    shader.inputs["Base Color"].default_value = (*rgb, 1.0)
    shader.inputs["Metallic"].default_value = .22
    shader.inputs["Roughness"].default_value = .36
    return m

face = material("Electric cyan", (.015,.69,.88))
rim = material("Ice cyan bevel", (.45,.90,1.0))
side = material("Deep teal side", (.015,.16,.23))
# CCW outline viewed from above, concave tail notch at index 2.
outline = [(0,1.65),(-1.02,-1.02),(0,-.52),(1.02,-1.02)]
verts = [(x*s,y*s,z) for s,z in [(1,.03),(1,.17),(.88,.34)] for x,y in outline]
faces = [(2,1,0),(3,2,0),(8,9,10),(8,10,11)]
materials = [2,2,0,0]
for start in (0,4):
    for i in range(4):
        j=(i+1)%4
        faces.append((start+i,start+j,start+4+j,start+4+i))
        materials.append(2 if start==0 else 1)
mesh=bpy.data.meshes.new("Luma navigation arrow")
mesh.from_pydata(verts,[],faces)
mesh.update()
ob=bpy.data.objects.new("Luma navigation arrow",mesh)
bpy.context.collection.objects.link(ob)
for m in (face,rim,side): ob.data.materials.append(m)
for poly,index in zip(mesh.polygons,materials): poly.material_index=index
mesh.calc_loop_triangles()
triangles=[]
for tri in mesh.loop_triangles:
    points=[[round(float(v),5) for v in (ob.matrix_world @ mesh.vertices[i].co)] for i in tri.vertices]
    triangles.append([points,list(ob.data.materials[tri.material_index].diffuse_color[:3])])
assert 0 < len(triangles) <= 64
out.parent.mkdir(parents=True,exist_ok=True)
bpy.ops.export_scene.gltf(filepath=str(out),export_format="GLB",export_animations=False,export_cameras=False,export_lights=False)
out.with_suffix(".json").write_text(json.dumps({"version":1,"kind":"navigation-arrow","triangles":triangles},separators=(",",":")),encoding="utf-8")
print(f"Exported original navigation arrow: {len(triangles)} triangles")
