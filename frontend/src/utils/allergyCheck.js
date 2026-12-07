import { allergyGroups } from '../data/allergyCrossReactions';

const words = (text) => String(text || '').toLowerCase().normalize('NFKC');
const contains = (text, term) => new RegExp(`(^|[^a-z])${term.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}(?![a-z])`).test(text);

/**
 * Deterministic allergy check for the visit form. Returns warnings; it never blocks saving.
 * kind 'same' = the medicine is in a group the patient is allergic to; 'related' = possible cross-reaction;
 * 'direct' = the patient's own allergy word appears in the medicines text.
 */
export function checkAllergies(allergiesText, medicinesText) {
  const allergies = words(allergiesText);
  const medicines = words(medicinesText);
  if (!allergies.trim() || !medicines.trim()) return [];
  const warnings = [];
  const seen = new Set();
  const add = (warning) => {
    const key = `${warning.kind}|${warning.medicine}`;
    if (!seen.has(key)) { seen.add(key); warnings.push(warning); }
  };
  for (const group of allergyGroups) {
    if (!group.triggers.some((trigger) => contains(allergies, trigger))) continue;
    group.drugs.filter((drug) => contains(medicines, drug)).forEach((drug) => add({ kind: 'same', group: group.label, medicine: drug }));
    group.related.filter((drug) => contains(medicines, drug)).forEach((drug) => add({ kind: 'related', group: group.label, medicine: drug }));
  }
  allergies.split(/[,;\n/]+| and /).map((item) => item.trim()).filter((item) => item.length >= 4)
    .filter((item) => contains(medicines, item) && !warnings.some((w) => w.medicine === item))
    .forEach((item) => add({ kind: 'direct', group: item, medicine: item }));
  return warnings;
}
