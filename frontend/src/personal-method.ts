export type Draft={title:string;goal:string;conditions:string[];assumptions:string[];subjectHints:string[];photographerHints:string[];frameIdeas:{title:string;description:string}[];notes:string[];sourceInspirationIds:number[]}

// Vue turns objects stored in a ref into proxies. Browser structuredClone cannot clone
// those proxies, so use a JSON-only copy for this server-provided draft before editing it.
export function copyDraft(value:unknown):Draft{
 const copy=JSON.parse(JSON.stringify(value)) as Draft
 // Older assistant saves kept each pair of hints as one object in subjectHints.
 // Split that legacy shape so the method remains readable and becomes normalized
 // the next time the user saves it.
 const legacy=(copy.subjectHints as unknown[]).filter((hint):hint is {subject?:unknown;photographer?:unknown}=>Boolean(hint)&&typeof hint==='object')
 if(legacy.length){
  copy.subjectHints=legacy.map(hint=>String(hint.subject||'')).filter(Boolean)
  copy.photographerHints=[...(copy.photographerHints||[]),...legacy.map(hint=>String(hint.photographer||'')).filter(Boolean)]
 }
 return copy
}
