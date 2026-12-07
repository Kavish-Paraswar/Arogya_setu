import test from 'node:test';
import assert from 'node:assert/strict';
import {apiError,fieldErrors} from '../src/utils/apiError.js';
import {registrationErrors,optionalNumber} from '../src/utils/registration.js';
import {notificationDestination} from '../src/utils/notificationDestination.js';
import {translateText,messages} from '../src/i18n/messages.js';
import {formatCurrency,formatDate,hasCompleteLocation} from '../src/utils/formatters.js';
const patient={name:'Fictional Patient',email:'patient@example.test',password:'Sample12345!',confirmPassword:'Sample12345!',role:'patient'};
test('registration catches malformed email and password mismatch before submitting',()=>{
 const errors=registrationErrors({...patient,email:'missing-at',confirmPassword:'wrong'},0);assert.ok(errors.email);assert.ok(errors.confirmPassword);
});
test('registration permits a valid patient and excludes public admin role',()=>{
 assert.deepEqual(registrationErrors(patient,0),{});assert.ok(registrationErrors({...patient,role:'admin'},0).role);
});
test('multibyte passwords respect the BCrypt byte bound',()=>{
 assert.ok(registrationErrors({...patient,password:'अ'.repeat(25)},0).password);
});
test('patient cannot advance without the whole location hierarchy',()=>{
 assert.ok(registrationErrors({...patient,state:'Maharashtra'},1).village);
 assert.equal(hasCompleteLocation({state:'Maharashtra',district:' ',taluka:'Test',village:'Test'}),false);
});
test('new doctor accepts zero experience and zero consultation fee',()=>{
 const form={role:'doctor',specializationId:'1',qualification:'MBBS',medicalCouncilName:'Test Council',medicalCouncilRegistrationNumber:'TEST-123',registrationState:'Maharashtra',experienceYears:'0',consultationFee:'0'};
 assert.deepEqual(registrationErrors(form,1),{});assert.equal(optionalNumber('0'),0);assert.equal(optionalNumber(''),undefined);
 assert.ok(registrationErrors({...form,experienceYears:'-1'},1).experienceYears);
});
test('network failures and timeouts produce actionable messages',()=>{
 assert.match(apiError({code:'ERR_NETWORK'}),/backend is running/);assert.match(apiError({code:'ECONNABORTED'}),/timed out/);
});
test('validation details and backend conflicts are retained',()=>{
 const error={response:{status:409,data:{message:'Selected slot is already booked',fieldErrors:{email:'Invalid'}}}};
 assert.match(apiError(error),/already booked/);assert.deepEqual(fieldErrors(error),{email:'Invalid'});
});
test('rate limiting tells the user to wait',()=>assert.match(apiError({response:{status:429}}),/one minute/));
test('notifications only point to destinations allowed for the role',()=>{
 assert.equal(notificationDestination('billing','patient'),'/receipts');assert.equal(notificationDestination('billing','admin'),'/admin/invoices');assert.equal(notificationDestination('billing','doctor'),'/profile');assert.equal(notificationDestination('https://untrusted.test','patient'),'/profile');
});
test('language switching returns localized UI text without altering unknown clinical text',()=>{
 assert.equal(translateText('Cancel','hi'),'रद्द करें');assert.equal(translateText('Cancel','mr'),'रद्द करा');assert.equal(translateText('Cancel','en'),'Cancel');assert.equal(translateText('Patient entered text','mr'),'Patient entered text');
});
test('every dictionary entry has Hindi and Marathi text',()=>{
 assert.ok(Object.keys(messages).length>200);for(const [key,translations] of Object.entries(messages)){assert.ok(translations.hi,key);assert.ok(translations.mr,key);}
});
test('currency keeps paise and date-only formatting does not shift the day',()=>{
 assert.match(formatCurrency(123.45),/123\.45/);assert.match(formatDate('2026-11-03'),/3/);assert.equal(formatDate(''),'');
});
