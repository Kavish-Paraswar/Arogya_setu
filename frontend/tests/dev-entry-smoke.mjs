// Smoke-check the actual Vite development transform; production builds use different interop.
// This checks entry-module initialization, not full browser rendering.
import vm from 'node:vm';
import assert from 'node:assert/strict';
const origin=process.env.DEV_SERVER_URL || 'http://127.0.0.1:5173';
const response=await fetch(`${origin}/src/App.jsx`);
assert.equal(response.status,200,'Vite must serve the application entry module');
const source=await response.text();
const react={lazy:loader=>({loader}),Suspense:()=>null};
const runtime={jsxDEV:(type,props)=>({type,props})};
const exportsFor=path=>path.includes('jsx-dev-runtime')?{default:runtime}:path.includes('/deps/react.js')?{default:react}:path.includes('@react-refresh')?{getRefreshReg:()=>()=>{},createSignatureFunctionForTransform:()=>value=>value}:{default:()=>null,createHotContext:()=>undefined,Navigate:()=>null,Route:()=>null,Routes:()=>null,useAuth:()=>({user:null})};
const context=vm.createContext({console,$RefreshReg$:()=>{},$RefreshSig$:()=>value=>value});
async function evaluate(code){
 const entry=new vm.SourceTextModule(code,{context,identifier:`${origin}/src/App.jsx`});
 await entry.link(path=>{
  const values=exportsFor(path);
  return new vm.SyntheticModule(Object.keys(values),function(){for(const [key,value] of Object.entries(values))this.setExport(key,value);},{context});
 });
 await entry.evaluate();
 assert.equal(typeof entry.namespace.default,'function');
 assert.ok(entry.namespace.default(),'App should construct its route tree');
}
// Ensure the harness detects the runtime failure that caused the blank screen.
await assert.rejects(()=>evaluate('const page=lazy(()=>null); const lazy=()=>null; export default function App(){}'),/before initialization/);
await evaluate(source);
console.log('PASS: Vite development entry initializes and constructs the route tree.');

