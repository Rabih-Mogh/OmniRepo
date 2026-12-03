"""Own code: the app's model with one more output, "weight": the heavy-or-light head of the full weights (one
512-to-4 linear layer: nothing, heavy, light, slightly heavy) applied to the model's last inner layer, for every
20 ms. The first output is untouched. Usage: make_weight_model.py <model-int8.onnx> <model.safetensors> <out.onnx>"""
import sys, json, struct, hashlib, os, numpy as np, onnx
from onnx import helper, numpy_helper, TensorProto
SRC, W, OUT = sys.argv[1:4]
f = open(W, 'rb'); n = struct.unpack('<Q', f.read(8))[0]; hdr = json.loads(f.read(n)); blob = f.read()
def tensor(name):
    m = hdr[name]; a, z = m['data_offsets']; return np.frombuffer(blob[a:z], '<f4').reshape(m['shape'])
hw, hb = tensor('heads.tafkheem_or_taqeeq.weight'), tensor('heads.tafkheem_or_taqeeq.bias')
assert hw.shape == (4, 512) and hb.shape == (4,), (hw.shape, hb.shape)
m = onnx.load(SRC)
INNER = '/layer_norm/LayerNormalization_output_0'
assert any(INNER in node.output for node in m.graph.node), 'inner layer not found'
m.graph.initializer.append(numpy_helper.from_array(np.ascontiguousarray(hw.T.astype(np.float32)), 'weight_head.w'))
m.graph.initializer.append(numpy_helper.from_array(hb.astype(np.float32), 'weight_head.b'))
m.graph.node.append(helper.make_node('MatMul', [INNER, 'weight_head.w'], ['weight_head.mm'], name='weight_head/MatMul'))
m.graph.node.append(helper.make_node('Add', ['weight_head.mm', 'weight_head.b'], ['weight'], name='weight_head/Add'))
m.graph.output.append(helper.make_tensor_value_info('weight', TensorProto.FLOAT, ['b', 'f', 4]))
onnx.checker.check_model(m)
onnx.save(m, OUT)
print(OUT, os.path.getsize(OUT), 'bytes (was', os.path.getsize(SRC), ') sha256', hashlib.sha256(open(OUT, 'rb').read()).hexdigest())
