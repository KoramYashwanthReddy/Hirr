import { useState, useEffect, useMemo } from 'react';
import { systemAdminFeaturesApi } from '../api/system-admin-features.api';
import type {
  CreateFeatureFlagPayload,
  EnvironmentItem,
  FeatureFlagItem,
  FeatureCatalogDiscovery,
} from '../types/system-admin-features.types';

const FLAG_KEY_REGEX = /^[A-Z0-9_]{3,100}$/;

export const toFlagKey = (raw: string): string =>
  raw.toUpperCase().replace(/[^A-Z0-9_]+/g, '_').replace(/^_+|_+$/g, '').slice(0, 100);

export const useCreateFeatureFlagForm = (
  isOpen: boolean,
  features: FeatureFlagItem[],
  environments: EnvironmentItem[],
  onSubmit: (payload: CreateFeatureFlagPayload) => Promise<unknown>,
  onClose: () => void,
) => {
  const [catalog, setCatalog] = useState<FeatureCatalogDiscovery | null>(null);
  const [selectedCatalogKey, setSelectedCatalogKey] = useState('');
  const [alreadyRegisteredNotice, setAlreadyRegisteredNotice] = useState<string | null>(null);
  const [customMode, setCustomMode] = useState(false);
  const [name, setName] = useState('');
  const [flagKey, setFlagKey] = useState('');
  const [category, setCategory] = useState('');
  const [moduleName, setModuleName] = useState('');
  const [owner, setOwner] = useState('');
  const [environment, setEnvironment] = useState('');
  const [targetingScope, setTargetingScope] = useState('');
  const [rolloutPercentage, setRolloutPercentage] = useState(100);
  const [enabled, setEnabled] = useState(false);
  const [tags, setTags] = useState('');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    if (!isOpen) return;
    setSelectedCatalogKey('');
    setAlreadyRegisteredNotice(null);
    setCustomMode(false);
    setName('');
    setFlagKey('');
    setCategory('');
    setModuleName('');
    setOwner('');
    setEnvironment(environments.find((e) => e.isDefault)?.key || environments[0]?.key || '');
    setTargetingScope('');
    setRolloutPercentage(100);
    setEnabled(false);
    setTags('');
    setDescription('');
    setFormError(null);
    systemAdminFeaturesApi.discoverFeatureCatalog().then(setCatalog).catch(() => setCatalog(null));
  }, [isOpen, environments]);

  const suggestions = useMemo(() => ({
    categories: catalog?.categories?.length ? catalog.categories : Array.from(new Set(features.map((f) => f.category).filter(Boolean))).sort(),
    modules: catalog?.modules?.length ? catalog.modules : Array.from(new Set(features.map((f) => f.moduleName || '').filter(Boolean))).sort(),
    owners: catalog?.owners?.length ? catalog.owners : Array.from(new Set(features.map((f) => f.owner || '').filter(Boolean))).sort(),
    scopes: catalog?.targetingScopes?.length ? catalog.targetingScopes : Array.from(new Set(features.map((f) => f.targetingScope || f.scope || '').filter(Boolean))).sort(),
  }), [catalog, features]);

  const selectImplementedFeature = (key: string) => {
    setSelectedCatalogKey(key);
    const match = catalog?.implementedFeatures.find((item) => item.flagKey === key);
    if (!match) {
      setAlreadyRegisteredNotice(null);
      return;
    }
    setName(match.name || '');
    setFlagKey(match.flagKey);
    setCategory(match.category || '');
    setModuleName(match.moduleName || '');
    setTargetingScope(match.targetingScope || '');
    setDescription(match.description || '');
    setFormError(null);
    setAlreadyRegisteredNotice(
      match.alreadyRegistered
        ? `"${match.name}" (${match.flagKey}) is already registered in the Feature Flag Registry. Edit it from the registry table, or enable Custom / Uncatalogued Key to register a separate variant.`
        : null
    );
  };

  const handleNameChange = (value: string) => {
    setName(value);
    if (customMode && !selectedCatalogKey) setFlagKey(toFlagKey(value));
  };

  const handleFlagKeyChange = (value: string) => {
    setFlagKey(value.toUpperCase().replace(/[^A-Z0-9_]/g, '').slice(0, 100));
  };

  const submit = async () => {
    setFormError(null);
    if (!name.trim()) return setFormError('Feature name is required.');
    if (!FLAG_KEY_REGEX.test(flagKey.trim())) {
      return setFormError('Flag key must be 3-100 uppercase letters, numbers, or underscores (e.g. AI_RESUME_PARSER).');
    }
    if (!category.trim()) return setFormError('Category is required.');
    setSubmitting(true);
    try {
      const created = await onSubmit({
        name: name.trim(),
        flagKey: flagKey.trim(),
        description: description.trim() || undefined,
        category: category.trim(),
        owner: owner.trim() || undefined,
        enabled,
        environment: environment.trim() || undefined,
        targetingScope: targetingScope.trim() || undefined,
        rolloutPercentage,
        tags: tags.trim() || undefined,
        moduleName: moduleName.trim() || undefined,
      });
      if (created) onClose();
      else setFormError('Unable to create feature flag. Check validation or duplicate key.');
    } catch (err: unknown) {
      setFormError(err instanceof Error ? err.message : 'Failed to create feature flag.');
    } finally {
      setSubmitting(false);
    }
  };

  return {
    implementedFeatures: catalog?.implementedFeatures ?? [],
    selectedCatalogKey, selectImplementedFeature, alreadyRegisteredNotice,
    customMode, setCustomMode: (v: boolean) => { setCustomMode(v); if (v) setAlreadyRegisteredNotice(null); },
    name, flagKey, category, setCategory, moduleName, setModuleName, owner, setOwner,
    environment, setEnvironment, targetingScope, setTargetingScope,
    rolloutPercentage, setRolloutPercentage, enabled, setEnabled, tags, setTags,
    description, setDescription, submitting, formError, suggestions,
    isKeyValid: FLAG_KEY_REGEX.test(flagKey.trim()),
    handleNameChange, handleFlagKeyChange, submit,
  };
};
