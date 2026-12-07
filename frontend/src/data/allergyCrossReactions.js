// Curated, conservative allergy groups for the opt-in allergy check (FEATURE_ALLERGY_CHECK_ENABLED).
// `triggers` are words a patient may write for the allergy; `drugs` are medicines (generic and common Indian
// brand names) in that group; `related` are medicines with a possible cross-reaction worth a second look.
// This is a prompt for the doctor to double-check, not a complete drug-interaction database.
export const allergyGroups = [
  {
    id: 'penicillin',
    label: 'Penicillin',
    triggers: ['penicillin', 'amoxicillin', 'amoxycillin', 'ampicillin', 'augmentin'],
    drugs: ['penicillin', 'amoxicillin', 'amoxycillin', 'ampicillin', 'cloxacillin', 'dicloxacillin', 'flucloxacillin',
      'piperacillin', 'benzathine', 'augmentin', 'co-amoxiclav', 'clavam', 'mox', 'novamox'],
    related: ['cefalexin', 'cephalexin', 'cefadroxil', 'cefixime', 'cefuroxime', 'cefpodoxime', 'ceftriaxone', 'cefotaxime']
  },
  {
    id: 'cephalosporin',
    label: 'Cephalosporin',
    triggers: ['cephalosporin', 'cefalexin', 'cephalexin', 'cefixime', 'ceftriaxone', 'cefuroxime'],
    drugs: ['cefalexin', 'cephalexin', 'cefadroxil', 'cefixime', 'cefuroxime', 'cefpodoxime', 'ceftriaxone', 'cefotaxime',
      'cefoperazone', 'taxim', 'zifi'],
    related: ['amoxicillin', 'ampicillin', 'penicillin']
  },
  {
    id: 'sulfa',
    label: 'Sulfa (sulphonamide)',
    triggers: ['sulfa', 'sulpha', 'sulfonamide', 'sulphonamide', 'cotrimoxazole', 'co-trimoxazole', 'septran', 'bactrim'],
    drugs: ['sulfamethoxazole', 'cotrimoxazole', 'co-trimoxazole', 'septran', 'bactrim', 'sulfasalazine', 'sulfadiazine',
      'sulfadoxine'],
    related: []
  },
  {
    id: 'nsaid',
    label: 'Aspirin / NSAID',
    triggers: ['aspirin', 'nsaid', 'ibuprofen', 'diclofenac', 'brufen', 'painkiller'],
    drugs: ['aspirin', 'ecosprin', 'disprin', 'ibuprofen', 'brufen', 'combiflam', 'diclofenac', 'voveran', 'aceclofenac',
      'naproxen', 'mefenamic', 'meftal', 'ketorolac', 'piroxicam', 'indomethacin', 'nimesulide', 'etoricoxib'],
    related: []
  },
  {
    id: 'paracetamol',
    label: 'Paracetamol',
    triggers: ['paracetamol', 'acetaminophen', 'crocin', 'dolo', 'calpol'],
    drugs: ['paracetamol', 'acetaminophen', 'crocin', 'dolo', 'calpol', 'combiflam'],
    related: []
  },
  {
    id: 'macrolide',
    label: 'Macrolide',
    triggers: ['macrolide', 'erythromycin', 'azithromycin', 'clarithromycin', 'azithral'],
    drugs: ['erythromycin', 'azithromycin', 'azithral', 'azee', 'clarithromycin'],
    related: []
  },
  {
    id: 'quinolone',
    label: 'Fluoroquinolone',
    triggers: ['quinolone', 'fluoroquinolone', 'ciprofloxacin', 'levofloxacin', 'ofloxacin', 'norfloxacin', 'cipro'],
    drugs: ['ciprofloxacin', 'ciplox', 'levofloxacin', 'ofloxacin', 'norfloxacin', 'moxifloxacin'],
    related: []
  },
  {
    id: 'tetracycline',
    label: 'Tetracycline',
    triggers: ['tetracycline', 'doxycycline', 'minocycline'],
    drugs: ['tetracycline', 'doxycycline', 'minocycline'],
    related: []
  },
  {
    id: 'nitroimidazole',
    label: 'Metronidazole',
    triggers: ['metronidazole', 'flagyl', 'tinidazole', 'ornidazole'],
    drugs: ['metronidazole', 'flagyl', 'metrogyl', 'tinidazole', 'ornidazole'],
    related: []
  },
  {
    id: 'opioid',
    label: 'Codeine / opioid',
    triggers: ['codeine', 'opioid', 'tramadol', 'morphine'],
    drugs: ['codeine', 'tramadol', 'morphine', 'tapentadol'],
    related: []
  }
];
