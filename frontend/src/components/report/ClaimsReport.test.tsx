import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import type { ReportClaim } from '../../lib/api/report';
import { ClaimsReport } from './ClaimsReport';

const weak: ReportClaim = {
  text: 'Built a stateless REST API with JWT',
  kind: 'project',
  status: 'contradicted',
  evidence: 'I kept the user id in a server session',
  better: 'Each request carries a signed token',
};
const good: ReportClaim = { text: 'Used MySQL for orders', kind: 'skill', status: 'supported', evidence: null, better: null };
const untested: ReportClaim = { text: 'Free-tier deploy', kind: 'project', status: 'untested', evidence: null, better: null };

describe('ClaimsReport', () => {
  it('lists claims that were not defended with evidence and a better answer', () => {
    render(<ClaimsReport claims={[weak, good, untested]} />);
    expect(screen.getByText('Built a stateless REST API with JWT')).toBeTruthy();
    expect(screen.getByText('Inconsistent')).toBeTruthy();
    expect(screen.getByText(/kept the user id/)).toBeTruthy();
    expect(screen.getByText(/signed token/)).toBeTruthy();
    expect(screen.getByText('1 of 3 claims')).toBeTruthy();
    expect(screen.getByText('1 claim was not tested in this session.')).toBeTruthy();
    expect(screen.queryByText('Used MySQL for orders')).toBeNull();
  });

  it('says so when every tested claim held up', () => {
    render(<ClaimsReport claims={[good]} />);
    expect(screen.getByText('Every claim we tested held up. Nice work.')).toBeTruthy();
  });
});