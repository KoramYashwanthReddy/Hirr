import { useState, FormEvent } from 'react';
import { registerApi } from '../api/register.api';

export const useRegisterProfile = (onComplete: () => void) => {
  const [firstName, setFirstName] = useState('');
  const [lastName, setLastName] = useState('');
  const [headline, setHeadline] = useState('');
  const [bio, setBio] = useState('');
  const [phone, setPhone] = useState('');
  const [country, setCountry] = useState('India');
  const [city, setCity] = useState('');
  const [currentStatus, setCurrentStatus] = useState('WORKING_PROFESSIONAL');
  const [isLoading, setIsLoading] = useState(false);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setErrorMessage(null);

    if (!firstName.trim()) {
      setErrorMessage('Please enter your first name.');
      return;
    }
    if (!lastName.trim()) {
      setErrorMessage('Please enter your last name.');
      return;
    }
    if (!headline.trim()) {
      setErrorMessage('Please provide a professional headline.');
      return;
    }

    setIsLoading(true);
    try {
      const res = await registerApi.saveInitialProfile({
        firstName: firstName.trim(),
        lastName: lastName.trim(),
        headline: headline.trim(),
        bio: bio.trim(),
        phone: phone.trim() || undefined,
        country: country.trim() || 'Global',
        city: city.trim() || 'Remote',
        currentStatus,
      });

      if (!res.success) {
        setErrorMessage(res.message || 'Failed to save initial profile.');
        return;
      }

      const fullName = `${firstName.trim()} ${lastName.trim()}`;
      localStorage.setItem('hyrr_user_name', fullName);
      localStorage.setItem('hyrr_user_first_name', firstName.trim());
      localStorage.setItem('hyrr_user_headline', headline.trim());

      onComplete();
    } catch {
      setErrorMessage('Network error while saving profile.');
    } finally {
      setIsLoading(false);
    }
  };

  const handleSkip = () => {
    onComplete();
  };

  return {
    firstName, setFirstName,
    lastName, setLastName,
    headline, setHeadline,
    bio, setBio,
    phone, setPhone,
    country, setCountry,
    city, setCity,
    currentStatus, setCurrentStatus,
    isLoading,
    errorMessage,
    handleSubmit,
    handleSkip,
  };
};
