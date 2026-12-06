// 공식 throwTransferError가 정규화한 코드다. 이 코드만 reason으로 Kotlin에 전달한다.
const TRANSFER_ERRORS = new Set(['TRANSFER_NOT_FOUND', 'SERVICE_UNAVAILABLE', 'FEATURE_NOT_APPROVED', 'INVALID_PARAMS', 'ISSUE_REJECTED', 'UNKNOWN_ERROR']);

function requestOptions({amount, depositBankCode, depositAccountNo}) {
  const options = {};
  if (amount !== undefined) {
    if (!Number.isSafeInteger(amount) || amount <= 0) throw new TypeError('amount must be a positive integer');
    options.amount = amount;
  }
  if ((depositBankCode === undefined) !== (depositAccountNo === undefined)) throw new TypeError('depositBankCode and depositAccountNo must be given together');
  if (depositBankCode !== undefined) {
    if (!Number.isSafeInteger(depositBankCode) || depositBankCode < 0) throw new TypeError('depositBankCode must be a non-negative integer');
    if (typeof depositAccountNo !== 'string' || !depositAccountNo.trim()) throw new TypeError('depositAccountNo is required');
    Object.assign(options, {depositBankCode, depositAccountNo});
  }
  return options;
}

export default ({sdk, available, requireCapability, domainError}) => {
  const rethrow = error => { throw TRANSFER_ERRORS.has(error?.code) ? domainError(error.code) : error; };
  return {
    capabilities: {
      TRANSFER: () => available(sdk.Transfer?.request) && available(sdk.Transfer?.getResult),
    },
    calls: {
      transferRequest: payload => {
        const options = requestOptions(payload);
        return () => { requireCapability('TRANSFER'); return Promise.resolve().then(() => sdk.Transfer.request(options)).catch(rethrow); };
      },
      transferResult: ({transferId}) => {
        if (typeof transferId !== 'string' || !transferId.trim()) throw new TypeError('transferId is required');
        return () => { requireCapability('TRANSFER'); return Promise.resolve().then(() => sdk.Transfer.getResult({transferId})).catch(rethrow); };
      },
    },
  };
};
