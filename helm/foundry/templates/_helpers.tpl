{{- define "foundry.labels" -}}
app.kubernetes.io/name: {{ .Chart.Name | quote }}
app.kubernetes.io/instance: {{ .Release.Name | quote }}
{{- end }}

{{- define "foundry.secret" -}}
{{- .Values.existingSecret | default (printf "%s-credentials" .Release.Name) | quote -}}
{{- end }}
