import React, { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { ecosystemApi } from '@/services/hireflowApi';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { Badge } from '@/components/common/Badge';
import { useToast } from '@/components/common/Toast';
import { Handshake, Send } from 'lucide-react';

export const PartnerPortalPage: React.FC = () => {
  const { toast } = useToast();
  const qc = useQueryClient();

  const [partnerName, setPartnerName] = useState('');
  const [website, setWebsite] = useState('');
  const [contactEmail, setContactEmail] = useState('');
  const [description, setDescription] = useState('');

  const [appTitle, setAppTitle] = useState('');
  const [appCategory, setAppCategory] = useState('DEVELOPER_TOOLS');
  const [appNotes, setAppNotes] = useState('');

  const { data: partners = [] } = useQuery({
    queryKey: ['partner-orgs'],
    queryFn: ecosystemApi.listPartners,
  });

  const primaryPartner = partners[0];

  const regMut = useMutation({
    mutationFn: () => ecosystemApi.registerPartner({ name: partnerName, website, contactEmail, description }),
    onSuccess: () => {
      setPartnerName('');
      qc.invalidateQueries({ queryKey: ['partner-orgs'] });
      toast({ title: 'Partner organization registered', type: 'success' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Registration failed', type: 'error' }),
  });

  const submitMut = useMutation({
    mutationFn: () =>
      ecosystemApi.submitPartnerApp({
        partnerOrgId: primaryPartner.partner.id,
        title: appTitle,
        category: appCategory,
        submissionNotes: appNotes,
      }),
    onSuccess: () => {
      setAppTitle('');
      setAppNotes('');
      qc.invalidateQueries({ queryKey: ['partner-orgs'] });
      toast({ title: 'Integration submitted for review', type: 'success' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Submission failed', type: 'error' }),
  });

  return (
    <div className="space-y-6 bg-[#FFFFFF] text-[#0F172A]">
      <div>
        <h1 className="text-2xl font-bold text-[#0F172A]">Technology Partner Portal</h1>
        <p className="text-sm text-[#64748B] mt-1">
          Dedicated partner workspace with isolated partner roles (Owner, Developer, Admin) for publishing Marketplace integrations.
        </p>
      </div>

      {!primaryPartner ? (
        <Card className="max-w-xl">
          <CardHeader>
            <div className="flex items-center gap-2"><Handshake className="h-4 w-4 text-[#2563EB]" /><h2 className="text-sm font-semibold">Register Partner Organization</h2></div>
          </CardHeader>
          <CardContent className="space-y-3">
            <input value={partnerName} onChange={(e) => setPartnerName(e.target.value)} placeholder="Partner Company Name" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
            <input value={website} onChange={(e) => setWebsite(e.target.value)} placeholder="https://partner.example.com" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
            <input value={contactEmail} onChange={(e) => setContactEmail(e.target.value)} placeholder="Partner Contact Email" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
            <textarea value={description} onChange={(e) => setDescription(e.target.value)} placeholder="Integration capabilities & support SLA" rows={3} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
            <Button onClick={() => regMut.mutate()} disabled={!partnerName.trim() || regMut.isPending} className="w-full">
              Register as HireFlow Partner
            </Button>
          </CardContent>
        </Card>
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader>
              <h2 className="text-sm font-semibold">{primaryPartner.partner.name}</h2>
              <Badge variant={primaryPartner.partner.verificationStatus === 'VERIFIED' ? 'success' : 'warning'}>
                {primaryPartner.partner.verificationStatus}
              </Badge>
            </CardHeader>
            <CardContent className="space-y-2 text-xs text-[#64748B]">
              <p><strong>Partner Role:</strong> <Badge variant="primary">{primaryPartner.memberRole}</Badge></p>
              <p><strong>Tier:</strong> {primaryPartner.partner.partnerTier}</p>
              <p><strong>Contact:</strong> {primaryPartner.partner.contactEmail}</p>
              <p><strong>Submissions:</strong> {primaryPartner.applications?.length ?? 0}</p>
            </CardContent>
          </Card>

          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Submit Integration to Marketplace</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={appTitle} onChange={(e) => setAppTitle(e.target.value)} placeholder="Integration Title" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <select value={appCategory} onChange={(e) => setAppCategory(e.target.value)} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
                <option value="PRODUCTIVITY">Productivity</option>
                <option value="COMMUNICATION">Communication</option>
                <option value="CALENDAR">Calendar</option>
                <option value="IDENTITY_AND_SSO">Identity &amp; SSO</option>
                <option value="HRMS">HRMS</option>
                <option value="APPLICANT_TRACKING">Applicant Tracking</option>
                <option value="CODING_PLATFORMS">Coding Platforms</option>
                <option value="DEVELOPER_TOOLS">Developer Tools</option>
                <option value="STORAGE">Storage</option>
                <option value="ANALYTICS">Analytics</option>
              </select>
              <textarea value={appNotes} onChange={(e) => setAppNotes(e.target.value)} placeholder="Architecture, scopes & verification notes" rows={3} className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <Button onClick={() => submitMut.mutate()} disabled={!appTitle.trim() || submitMut.isPending} className="w-full">
                <Send className="h-3.5 w-3.5" /> Submit Integration
              </Button>
            </CardContent>
          </Card>

          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Submission History</h2></CardHeader>
            <CardContent className="space-y-2.5">
              {(primaryPartner.applications ?? []).length === 0 ? (
                <p className="text-xs text-[#64748B]">No submissions yet.</p>
              ) : (
                primaryPartner.applications.map((pa: { id: number; title: string; category: string; reviewStatus: string; reviewNotes?: string }) => (
                  <div key={pa.id} className="rounded-xl border border-[#E2E8F0] p-3 bg-[#F8FAFC] text-xs space-y-1">
                    <div className="flex items-center justify-between">
                      <span className="font-semibold text-[#0F172A]">{pa.title}</span>
                      <Badge variant={pa.reviewStatus === 'APPROVED' ? 'success' : 'primary'}>{pa.reviewStatus}</Badge>
                    </div>
                    <p className="text-[#64748B]">{pa.category}</p>
                    {pa.reviewNotes && <p className="text-[#64748B]">Admin: {pa.reviewNotes}</p>}
                  </div>
                ))
              )}
            </CardContent>
          </Card>
        </div>
      )}
    </div>
  );
};
