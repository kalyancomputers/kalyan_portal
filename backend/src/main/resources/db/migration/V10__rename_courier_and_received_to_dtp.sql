-- "Sent by courier" is now "DTP submitted", and "Received" is now "DTP order". The dates and expected days stay.
UPDATE project_stages SET stage = 'DTP_SUBMITTED' WHERE stage = 'COURIER';
UPDATE project_stages SET stage = 'DTP_ORDER' WHERE stage = 'RECEIVED';
UPDATE stage_timelines SET stage = 'DTP_SUBMITTED' WHERE stage = 'COURIER';
UPDATE stage_timelines SET stage = 'DTP_ORDER' WHERE stage = 'RECEIVED';
