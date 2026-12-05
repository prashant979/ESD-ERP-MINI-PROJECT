import client from './client.js';

/** Removes empty filter values so the URL stays clean. */
function cleanParams(filters = {}) {
  return Object.fromEntries(
    Object.entries(filters).filter(([, v]) => v !== '' && v !== null && v !== undefined)
  );
}

export const getOffers = () => client.get('/api/placements').then((r) => r.data);

export const getOffer = (offerId) => client.get(`/api/placements/${offerId}`).then((r) => r.data);

export const getEligibleStudents = (offerId, filters) =>
  client
    .get(`/api/placements/${offerId}/students/eligible`, { params: cleanParams(filters) })
    .then((r) => r.data);

export const getAppliedStudents = (offerId, filters) =>
  client
    .get(`/api/placements/${offerId}/students/applied`, { params: cleanParams(filters) })
    .then((r) => r.data);

export const selectStudents = (offerId, studentIds, comments) =>
  client
    .post(`/api/placements/${offerId}/selections`, { studentIds, comments: comments || null })
    .then((r) => r.data);

export const unselectStudent = (offerId, studentId) =>
  client.delete(`/api/placements/${offerId}/selections/${studentId}`);

/**
 * Opens the CV PDF in a new tab. The JWT must be sent, so a plain <a href> won't work.
 * The tab is opened first (during the click) so popup blockers allow it.
 */
export const openCv = async (offerId, applicationId) => {
  const tab = window.open('', '_blank');
  try {
    const res = await client.get(`/api/placements/${offerId}/applications/${applicationId}/cv`, {
      responseType: 'blob',
    });
    const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
    if (tab) {
      tab.location.href = url;
    } else {
      window.location.assign(url);
    }
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } catch (err) {
    if (tab) tab.close();
    // Blob responses hide the JSON error body; read it so errorMessage() can show it.
    if (err.response?.data instanceof Blob) {
      try {
        err.response.data = JSON.parse(await err.response.data.text());
      } catch {
        /* keep original */
      }
    }
    throw err;
  }
};

export const getDomains = () => client.get('/api/lookups/domains').then((r) => r.data);

export const getSpecialisations = () =>
  client.get('/api/lookups/specialisations').then((r) => r.data);
