const fs = require("fs");
const path = require("path");
const langDir = path.resolve(__dirname, "..", "src", "main", "resources", "assets", "mozzarella", "lang");
const zh = JSON.parse(fs.readFileSync(path.join(langDir, "zh_cn.json"), "utf8"));
const en = JSON.parse(fs.readFileSync(path.join(langDir, "en_us.json"), "utf8"));
const zhKeys = Object.keys(zh), enKeys = Object.keys(en);
console.log("zh keys:", zhKeys.length, " en keys:", enKeys.length);
const onlyZh = zhKeys.filter(k => !(k in en));
const onlyEn = enKeys.filter(k => !(k in zh));
console.log("only in zh (" + onlyZh.length + "):", onlyZh.join("\n  "));
console.log("only in en (" + onlyEn.length + "):", onlyEn.join("\n  "));
// 检查已删除键是否残留
for (const stale of ["knife_locked", "haiqingKnifeMaxTeammates"]) {
  const hit = zhKeys.filter(k => k.includes(stale));
  if (hit.length) console.log("STALE zh:", hit.join(", "));
}
