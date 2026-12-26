/** Saves a PDF that is already loaded in the downloads of the user. */
export function savePdf(content: Uint8Array, fileName: string): void {
  const url = URL.createObjectURL(new Blob([content.slice()], { type: 'application/pdf' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = /\.pdf$/i.test(fileName) ? fileName : `${fileName}.pdf`;
  link.click();
  // Later, because some browsers read the file only after the click
  setTimeout(() => URL.revokeObjectURL(url), 60_000);
}
