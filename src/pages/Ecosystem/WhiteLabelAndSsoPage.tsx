import React, { useState, useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { ecosystemApi } from '@/services/hireflowApi';
import { Card, CardContent, CardHeader } from '@/components/common/Card';
import { Button } from '@/components/common/Button';
import { Badge } from '@/components/common/Badge';
import { useToast } from '@/components/common/Toast';
import { Palette, Globe, Lock, RotateCcw, CheckCircle2 } from 'lucide-react';

type WlTab = 'branding' | 'domains' | 'sso';

export const WhiteLabelAndSsoPage: React.FC = () => {
  const { toast } = useToast();
  const qc = useQueryClient();
  const [tab, setTab] = useState<WlTab>('branding');

  // Branding state
  const [brandName, setBrandName] = useState('HireFlow');
  const [logoUrl, setLogoUrl] = useState('/hireflow-logo.jpg');
  const [faviconUrl, setFaviconUrl] = useState('/hireflow-logo.jpg');
  const [primaryColor, setPrimaryColor] = useState('#2563EB');
  const [loginHeadline, setLoginHeadline] = useState('Sign in to your talent workspace');
  const [candidatePortalTitle, setCandidatePortalTitle] = useState('Candidate Assessment Portal');
  const [footerText, setFooterText] = useState('Powered by HireFlow');

  // Domain state
  const [domainInput, setDomainInput] = useState('');

  // SSO state
  const [providerType, setProviderType] = useState('OIDC');
  const [ssoDisplayName, setSsoDisplayName] = useState('');
  const [issuerUri, setIssuerUri] = useState('');
  const [authEndpoint, setAuthEndpoint] = useState('');
  const [tokenEndpoint, setTokenEndpoint] = useState('');
  const [ssoLoginUrl, setSsoLoginUrl] = useState('');
  const [entityId, setEntityId] = useState('');
  const [clientId, setClientId] = useState('');
  const [clientSecret, setClientSecret] = useState('');
  const [certPem, setCertPem] = useState('');
  const [verifiedDomain, setVerifiedDomain] = useState('');
  const [allowFallback, setAllowFallback] = useState(true);

  const { data: versions = [] } = useQuery({
    queryKey: ['wl-branding-versions'],
    queryFn: ecosystemApi.listBrandingVersions,
  });

  const { data: domains = [] } = useQuery({
    queryKey: ['wl-custom-domains'],
    queryFn: ecosystemApi.listDomains,
    enabled: tab === 'domains' || tab === 'sso',
  });

  const { data: sso } = useQuery({
    queryKey: ['enterprise-sso'],
    queryFn: ecosystemApi.getSsoConfig,
    enabled: tab === 'sso',
  });

  useEffect(() => {
    if (sso) {
      setProviderType(sso.providerType || 'OIDC');
      setSsoDisplayName(sso.displayName || '');
      setIssuerUri(sso.issuerUri || '');
      setAuthEndpoint(sso.authorizationEndpoint || '');
      setTokenEndpoint(sso.tokenEndpoint || '');
      setSsoLoginUrl(sso.ssoLoginUrl || '');
      setEntityId(sso.entityId || '');
      setClientId(sso.clientId || '');
      setVerifiedDomain(sso.verifiedDomain || '');
      setAllowFallback(sso.allowPasswordFallback ?? true);
    }
  }, [sso]);

  const saveDraftMut = useMutation({
    mutationFn: () =>
      ecosystemApi.saveBrandingDraft({
        brandName,
        logoUrl: logoUrl || undefined,
        faviconUrl: faviconUrl || undefined,
        primaryColor,
        secondaryColor: '#F8FAFC',
        surfaceColor: '#FFFFFF',
        textColor: '#0F172A',
        loginHeadline,
        candidatePortalTitle,
        footerText,
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['wl-branding-versions'] });
      toast({ title: 'White-label draft saved', type: 'success' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Branding rejected (check hex color / safe URLs)', type: 'error' }),
  });

  const publishMut = useMutation({
    mutationFn: (id: number) => ecosystemApi.publishBranding(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['wl-branding-versions'] });
      toast({ title: 'White-label branding published', type: 'success' });
    },
  });

  const registerDomainMut = useMutation({
    mutationFn: () => ecosystemApi.registerDomain(domainInput),
    onSuccess: () => {
      setDomainInput('');
      qc.invalidateQueries({ queryKey: ['wl-custom-domains'] });
      toast({ title: 'Domain registered — add the TXT DNS record to verify', type: 'info' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'Domain registration failed', type: 'error' }),
  });

  const verifyDomainMut = useMutation({
    mutationFn: (id: number) => ecosystemApi.verifyDomain(id),
    onSuccess: (res) => {
      qc.invalidateQueries({ queryKey: ['wl-custom-domains'] });
      toast({ title: `Domain status: ${res.status}`, description: res.lastCheckDetails, type: res.status === 'ACTIVE' ? 'success' : 'info' });
    },
  });

  const saveSsoMut = useMutation({
    mutationFn: () =>
      ecosystemApi.saveSsoConfig({
        providerType,
        displayName: ssoDisplayName,
        issuerUri,
        authorizationEndpoint: authEndpoint,
        tokenEndpoint,
        ssoLoginUrl,
        entityId,
        clientId,
        clientSecret: clientSecret || undefined,
        x509CertificatePem: certPem || undefined,
        verifiedDomain,
        allowPasswordFallback: allowFallback,
      }),
    onSuccess: () => {
      setClientSecret('');
      qc.invalidateQueries({ queryKey: ['enterprise-sso'] });
      toast({ title: 'SSO draft saved (password fallback preserved)', type: 'success' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'SSO validation failed', type: 'error' }),
  });

  const verifySsoMut = useMutation({
    mutationFn: (activate: boolean) => ecosystemApi.verifySsoConfig(activate),
    onSuccess: (res) => {
      qc.invalidateQueries({ queryKey: ['enterprise-sso'] });
      toast({ title: `SSO ${res.status}`, type: 'success' });
    },
    onError: (err: unknown) =>
      toast({ title: (err as { response?: { data?: { message?: string } } })?.response?.data?.message || 'SSO verification failed', type: 'error' }),
  });

  return (
    <div className="space-y-6 bg-[#FFFFFF] text-[#0F172A]">
      <div>
        <h1 className="text-2xl font-bold text-[#0F172A]">White-Label SaaS, Custom Domains &amp; Enterprise SSO</h1>
        <p className="text-sm text-[#64748B] mt-1">
          Configure sanitized tenant branding with version rollback, DNS-verified custom domains, and OIDC / SAML 2.0 single sign-on.
        </p>
      </div>

      <div className="flex flex-wrap gap-2 border-b border-[#E2E8F0] pb-3">
        {[
          { id: 'branding' as const, label: 'White-Label Branding', icon: Palette },
          { id: 'domains' as const, label: 'Custom Domains', icon: Globe },
          { id: 'sso' as const, label: 'Enterprise SSO', icon: Lock },
        ].map((t) => {
          const Icon = t.icon;
          return (
            <button
              key={t.id}
              onClick={() => setTab(t.id)}
              className={`inline-flex items-center gap-2 rounded-xl px-3.5 py-2 text-xs font-medium cursor-pointer ${
                tab === t.id ? 'bg-[#2563EB] text-white' : 'bg-[#F8FAFC] text-[#64748B] border border-[#E2E8F0]'
              }`}
            >
              <Icon className="h-3.5 w-3.5" /> {t.label}
            </button>
          );
        })}
      </div>

      {tab === 'branding' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Theme &amp; Portal Branding</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={brandName} onChange={(e) => setBrandName(e.target.value)} placeholder="Organization Brand Name" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={logoUrl} onChange={(e) => setLogoUrl(e.target.value)} placeholder="Logo URL (https://...)" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={faviconUrl} onChange={(e) => setFaviconUrl(e.target.value)} placeholder="Favicon URL (https://...)" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <div className="flex items-center gap-2">
                <label className="text-xs text-[#64748B]">Accent (#RRGGBB)</label>
                <input value={primaryColor} onChange={(e) => setPrimaryColor(e.target.value)} className="flex-1 rounded-xl border border-[#E2E8F0] px-3 py-1.5 text-sm font-mono" />
              </div>
              <input value={loginHeadline} onChange={(e) => setLoginHeadline(e.target.value)} placeholder="Login headline" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={candidatePortalTitle} onChange={(e) => setCandidatePortalTitle(e.target.value)} placeholder="Candidate portal title" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={footerText} onChange={(e) => setFooterText(e.target.value)} placeholder="Footer text" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <Button onClick={() => saveDraftMut.mutate()} disabled={saveDraftMut.isPending} className="w-full">
                Save Branding Draft
              </Button>
            </CardContent>
          </Card>

          <div className="lg:col-span-2 space-y-6">
            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Live Preview</h2></CardHeader>
              <CardContent>
                <div className="rounded-2xl border border-[#E2E8F0] bg-[#F8FAFC] p-6">
                  <div className="max-w-md mx-auto rounded-2xl border border-[#E2E8F0] bg-white p-6 space-y-4">
                    <div className="flex items-center justify-between">
                      <div className="flex items-center gap-2">
                        <img src={logoUrl || '/hireflow-logo.jpg'} alt="Brand logo" className="h-7 w-7 rounded-lg object-contain border border-[#E2E8F0] bg-white p-0.5" />
                        <span className="font-bold text-base" style={{ color: primaryColor }}>{brandName || 'HireFlow'}</span>
                      </div>
                      <Badge variant="outline">{candidatePortalTitle}</Badge>
                    </div>
                    <h3 className="text-lg font-bold text-[#0F172A]">{loginHeadline}</h3>
                    <button type="button" className="w-full rounded-xl py-2 text-xs font-semibold text-white" style={{ backgroundColor: primaryColor }}>
                      Continue to Portal
                    </button>
                    <p className="text-[11px] text-center text-[#64748B]">{footerText}</p>
                  </div>
                </div>
              </CardContent>
            </Card>

            <Card>
              <CardHeader><h2 className="text-sm font-semibold">Branding Version History (Publish / Rollback)</h2></CardHeader>
              <CardContent className="space-y-2">
                {versions.map((v) => (
                  <div key={v.id} className="flex items-center justify-between rounded-xl border border-[#E2E8F0] p-3 text-xs bg-[#F8FAFC]">
                    <div>
                      <span className="font-semibold">v{v.version} • {v.brandName}</span>
                      <Badge className="ml-2" variant={v.status === 'PUBLISHED' ? 'success' : 'outline'}>{v.status}</Badge>
                    </div>
                    {v.status !== 'PUBLISHED' && (
                      <Button size="sm" variant="outline" onClick={() => publishMut.mutate(v.id)}>
                        <RotateCcw className="h-3 w-3" /> {v.status === 'ARCHIVED' ? 'Rollback' : 'Publish'}
                      </Button>
                    )}
                  </div>
                ))}
              </CardContent>
            </Card>
          </div>
        </div>
      )}

      {tab === 'domains' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <Card>
            <CardHeader><h2 className="text-sm font-semibold">Register Custom Domain</h2></CardHeader>
            <CardContent className="space-y-3">
              <input value={domainInput} onChange={(e) => setDomainInput(e.target.value)} placeholder="careers.yourcompany.com" className="w-full rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <p className="text-xs text-[#64748B]">Domains remain inactive until DNS TXT ownership and HTTPS TLS handshake both verify.</p>
              <Button onClick={() => registerDomainMut.mutate()} disabled={!domainInput.trim() || registerDomainMut.isPending} className="w-full">
                Register Domain
              </Button>
            </CardContent>
          </Card>
          <Card className="lg:col-span-2">
            <CardHeader><h2 className="text-sm font-semibold">Registered Domains</h2></CardHeader>
            <CardContent className="space-y-3">
              {domains.map((d) => (
                <div key={d.id} className="rounded-xl border border-[#E2E8F0] p-4 bg-[#F8FAFC] space-y-2">
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-sm">{d.domainName}</span>
                    <div className="flex gap-2">
                      <Badge variant={d.status === 'ACTIVE' ? 'success' : 'warning'}>{d.status}</Badge>
                      <Badge variant="outline">TLS: {d.tlsStatus}</Badge>
                      <Button size="sm" onClick={() => verifyDomainMut.mutate(d.id)}>Verify DNS &amp; TLS</Button>
                    </div>
                  </div>
                  <p className="text-xs text-[#64748B]">DNS TXT value: <code className="bg-white border border-[#E2E8F0] px-1.5 py-0.5 rounded">{d.verificationToken}</code></p>
                  {d.lastCheckDetails && <p className="text-xs text-[#64748B]">{d.lastCheckDetails}</p>}
                </div>
              ))}
            </CardContent>
          </Card>
        </div>
      )}

      {tab === 'sso' && (
        <Card>
          <CardHeader>
            <h2 className="text-sm font-semibold">Enterprise SSO Configuration</h2>
            <div className="flex gap-2">
              {sso && <Badge variant={sso.status === 'ACTIVE' ? 'success' : 'warning'}>{sso.status}</Badge>}
              {sso?.domainVerified && <Badge variant="success"><CheckCircle2 className="h-3 w-3" /> Domain Verified</Badge>}
            </div>
          </CardHeader>
          <CardContent className="space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <select value={providerType} onChange={(e) => setProviderType(e.target.value)} className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm bg-white">
                <option value="OIDC">OpenID Connect (OIDC)</option>
                <option value="ENTRA_ID">Microsoft Entra ID</option>
                <option value="GOOGLE_WORKSPACE">Google Workspace</option>
                <option value="SAML2">SAML 2.0</option>
              </select>
              <input value={ssoDisplayName} onChange={(e) => setSsoDisplayName(e.target.value)} placeholder="Display Name" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={issuerUri} onChange={(e) => setIssuerUri(e.target.value)} placeholder="Issuer URI (https://...)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              <input value={verifiedDomain} onChange={(e) => setVerifiedDomain(e.target.value)} placeholder="Verified custom domain (from Domains tab)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
              {providerType === 'SAML2' ? (
                <>
                  <input value={entityId} onChange={(e) => setEntityId(e.target.value)} placeholder="SAML Entity ID" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                  <input value={ssoLoginUrl} onChange={(e) => setSsoLoginUrl(e.target.value)} placeholder="SAML SSO Login URL (https://...)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                  <textarea value={certPem} onChange={(e) => setCertPem(e.target.value)} placeholder="-----BEGIN CERTIFICATE----- ..." rows={3} className="md:col-span-2 rounded-xl border border-[#E2E8F0] px-3 py-2 text-xs font-mono" />
                </>
              ) : (
                <>
                  <input value={authEndpoint} onChange={(e) => setAuthEndpoint(e.target.value)} placeholder="Authorization Endpoint (https://...)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                  <input value={tokenEndpoint} onChange={(e) => setTokenEndpoint(e.target.value)} placeholder="Token Endpoint (https://...)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                  <input value={clientId} onChange={(e) => setClientId(e.target.value)} placeholder="Client ID" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                  <input type="password" value={clientSecret} onChange={(e) => setClientSecret(e.target.value)} placeholder="Client Secret (encrypted at rest)" className="rounded-xl border border-[#E2E8F0] px-3 py-2 text-sm" />
                </>
              )}
            </div>
            <label className="flex items-center gap-2 text-xs text-[#64748B]">
              <input type="checkbox" checked={allowFallback} onChange={(e) => setAllowFallback(e.target.checked)} />
              Keep password authentication fallback enabled until SSO is verified
            </label>
            {sso?.lastError && <p className="text-xs text-red-600">{sso.lastError}</p>}
            <div className="flex flex-wrap gap-2">
              <Button onClick={() => saveSsoMut.mutate()} disabled={saveSsoMut.isPending}>Save SSO Configuration</Button>
              <Button variant="outline" onClick={() => verifySsoMut.mutate(false)}>Validate Config</Button>
              <Button variant="success" onClick={() => verifySsoMut.mutate(true)}>Verify &amp; Activate SSO</Button>
            </div>
          </CardContent>
        </Card>
      )}
    </div>
  );
};
