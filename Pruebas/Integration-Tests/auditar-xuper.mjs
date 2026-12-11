import { execFile } from "node:child_process";
import { promisify } from "node:util";
import fs from "node:fs/promises";
import path from "node:path";

const command = promisify(execFile);
const gh = async (...args) => JSON.parse((await command("gh", ["api", ...args], {maxBuffer: 32 * 1024 * 1024})).stdout);
const owner = "xuper-plugin";
const query = 'query($after:String){repositoryOwner(login:"xuper-plugin"){repositories(first:100,after:$after,privacy:PUBLIC,ownerAffiliations:OWNER){nodes{name defaultBranchRef{target{oid}}} pageInfo{endCursor hasNextPage}}}}';
const repos = [];
let after;
do {
    const args = ["graphql", "-f", "query=" + query];
    if (after) args.push("-f", "after=" + after);
    const {data} = await gh(...args);
    const page = data.repositoryOwner.repositories;
    repos.push(...page.nodes);
    after = page.pageInfo.hasNextPage && page.pageInfo.endCursor;
} while (after);
const data = [];
const cache = process.env.CUYTV_AUDIT_CACHE;
if (cache) await fs.mkdir(cache,{recursive:true});
async function checked(repo) {
    const file = cache && path.join(cache,repo.name+"-"+repo.defaultBranchRef?.target.oid+".json");
    if (file) { try { return JSON.parse(await fs.readFile(file,"utf8")); } catch {} }
    for (let attempt=0; ; attempt++) {
        try {
            const row=await inspect(repo);
            if(file) await fs.writeFile(file,JSON.stringify(row));
            return row;
        } catch(error) {
            if(attempt >= 3) throw error;
            await new Promise(done=>setTimeout(done,1000*(attempt+1)));
        }
    }
}
async function inspect(repo) {
    const sha = repo.defaultBranchRef?.target.oid;
    const row = {repo: repo.name, sha, manifests: [], contracts: []};
    if (!sha) return row;
    const base = owner + "/" + repo.name;
    const tree = await gh("repos/" + base + "/git/trees/" + sha + "?recursive=1");
    if (tree.truncated) throw Error("Árbol incompleto: " + repo.name);
    const paths = tree.tree.filter(x => x.type === "blob").map(x => x.path);
    for (const file of paths.filter(p => /(^|\/)(kino-plugin|contract)\.json$/i.test(p))) {
        const raw = await fetch("https://raw.githubusercontent.com/" + base + "/" + sha + "/" + file);
        if (!raw.ok) throw Error(repo.name + "/" + file + " HTTP " + raw.status);
        const m = JSON.parse((await raw.text()).replace(/^\uFEFF/,""));
        if (file.endsWith("contract.json")) {
            row.contracts.push({path:file, fields:Object.keys(m).sort(), functions:Object.keys(m.functions ?? {}), version:m.apiVersion ?? m.version ?? null});
            continue;
        }
        const entry = m.entry ? path.posix.join(path.posix.dirname(file),m.entry) : null;
        const nested = x => x && typeof x === "object" ? Object.keys(x) : [];
        row.manifests.push({path:file,id:m.id,name:m.name,version:m.version,apiVersion:m.apiVersion,
            entry,entryExists:paths.includes(entry),capabilities:m.capabilities??[],fields:Object.keys(m).sort(),
            discoverable:m.discoverable !== false, categories:m.categories??[], tags:m.tags??[], recommends:m.recommends??null, setupFields:nested(m.setup), bundlesFields:nested(m.bundles), jobs:nested(m.jobs), sectionFields:nested(m.section), screenFields:nested(m.screen), panelFields:nested(m.panel), secretNames:nested(m.secrets), provides:Object.fromEntries(Object.entries(m.provides??{}).map(([key,val])=>[key,nested(val?.calls)])),
            consumes:m.consumes??null,requires:m.requires??null,settings:(Array.isArray(m.settings)?m.settings:[]).map(s=>({key:s.key,type:s.type})),
            hostCount:Array.isArray(m.hosts)?m.hosts.length:null,fetchHostsMode:typeof m.fetchHosts==="string"?m.fetchHosts:null,
            browser:m.browser??null,signedDeclaration:!!m.signature?.value});
    }
    return row;
}
let cursor=0;
await Promise.all(Array.from({length:6},async()=>{while(cursor<repos.length){const repo=repos[cursor++];data.push(await checked(repo));}}));
data.sort((a,b)=>a.repo.localeCompare(b.repo));
const output=process.argv[2];
if(!output) throw Error("Indica la ruta JSON de destino");
await fs.writeFile(output,JSON.stringify(data,null,2)+"\n");
console.log(data.length+" repositorios, "+data.flatMap(x=>x.manifests).length+" manifiestos y "+data.flatMap(x=>x.contracts).length+" contratos.");
