// Integer polygon union. Quantize offsets relative to this tile to avoid
// floating-point sweep errors at co-linear joins; reconstruct holes explicitly.
if(typeof importScripts==='function')importScripts('lib/clipper.js')
function mergeDecks(decks,C){
  if(!decks.length)return []
  const [x,y]=decks[0][0],scale=1e7
  const clip=new C.Clipper(),tree=new C.PolyTree()
  const paths=decks.map(ring=>{
    const path=ring.slice(0,-1).map(p=>({X:Math.round((p[0]-x)*scale),Y:Math.round((p[1]-y)*scale)}))
    if(!C.Clipper.Orientation(path))path.reverse()
    return path
  })
  clip.AddPaths(paths,C.PolyType.ptSubject,true)
  if(!clip.Execute(C.ClipType.ctUnion,tree,C.PolyFillType.pftNonZero,C.PolyFillType.pftNonZero))throw Error('union')
  function restore(path){
    const ring=path.map(p=>[x+p.X/scale,y+p.Y/scale])
    ring.push(ring[0]);return ring
  }
  return C.JS.PolyTreeToExPolygons(tree).map(p=>[restore(p.outer),...p.holes.map(restore)])
}
if(typeof module!=='undefined')module.exports=mergeDecks
else self.onmessage=({data:{epoch,decks}})=>{
  try{self.postMessage({epoch,merged:mergeDecks(decks,self.ClipperLib)})}
  catch(e){self.postMessage({epoch,error:e.name})}
}
