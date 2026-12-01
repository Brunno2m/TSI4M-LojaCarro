"""Valida no Django; o Spring Boot valida novamente todas as regras de negócio."""
from django import forms
from django.utils import timezone


class AgendamentoForm(forms.Form):
    inicio = forms.DateTimeField(
        label="Data e horário do Test Drive (30 minutos)",
        input_formats=["%Y-%m-%dT%H:%M"],
        widget=forms.DateTimeInput(
            format="%Y-%m-%dT%H:%M",
            attrs={"type": "datetime-local", "step": "60"},
        ),
    )

    def clean_inicio(self):
        inicio = self.cleaned_data["inicio"]
        if inicio <= timezone.now():
            raise forms.ValidationError("Escolha uma data e um horário futuros.")
        return inicio

    def inicio_api(self):
        # O Spring Boot espera horário local, sem fuso, no formato ISO.
        return timezone.localtime(self.cleaned_data["inicio"]).strftime("%Y-%m-%dT%H:%M:%S")
