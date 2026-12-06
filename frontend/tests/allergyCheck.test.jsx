import React from 'react';
import { describe, expect, it } from 'vitest';
import { render, screen } from '@testing-library/react';
import { LocaleProvider } from '../src/state/LocaleContext';
import AllergyWarnings from '../src/components/AllergyWarnings';
import { checkAllergies } from '../src/utils/allergyCheck';

describe('checkAllergies', () => {
  it('flags medicines in the same group as a recorded allergy', () => {
    const warnings = checkAllergies('Penicillin', 'Tab Amoxicillin 500mg TDS, Paracetamol 500mg');
    expect(warnings).toEqual([{ kind: 'same', group: 'Penicillin', medicine: 'amoxicillin' }]);
  });

  it('marks possible cross-reactions separately', () => {
    expect(checkAllergies('penicillin allergy', 'Cefixime 200 mg')).toEqual([
      { kind: 'related', group: 'Penicillin', medicine: 'cefixime' }
    ]);
  });

  it('matches common brand names and free-text allergies', () => {
    expect(checkAllergies('sulpha drugs', 'Septran DS twice daily').map((w) => w.medicine)).toEqual(['septran']);
    expect(checkAllergies('Chlorhexidine', 'chlorhexidine mouthwash')).toEqual([
      { kind: 'direct', group: 'chlorhexidine', medicine: 'chlorhexidine' }
    ]);
  });

  it('stays quiet without a match, without allergies, or on partial words', () => {
    expect(checkAllergies('Penicillin', 'Paracetamol 500mg')).toEqual([]);
    expect(checkAllergies('', 'Amoxicillin')).toEqual([]);
    expect(checkAllergies('Dolo', 'Dolomite powder')).toEqual([]);
  });
});

describe('AllergyWarnings', () => {
  const wrap = (ui) => render(<LocaleProvider>{ui}</LocaleProvider>);

  it('shows recorded allergies and a non-blocking warning', () => {
    wrap(<AllergyWarnings allergies="Aspirin" medicines="Ibuprofen 400mg" />);
    expect(screen.getByText(/Recorded allergies:/)).toHaveTextContent('Recorded allergies: Aspirin');
    expect(screen.getByRole('alert')).toHaveTextContent('ibuprofen: patient reports Aspirin / NSAID allergy');
    expect(screen.getByText('A reminder only. You can still save the visit.')).toBeInTheDocument();
  });

  it('says when no allergies are recorded', () => {
    wrap(<AllergyWarnings allergies={null} medicines="Amoxicillin" />);
    expect(screen.getByText(/Recorded allergies:/)).toHaveTextContent('Recorded allergies: None recorded');
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });
});
