import discord
from discord.ext import commands
from discord.ui import View, Button, Select, Modal, TextInput
import traceback
import json
from datetime import datetime, timedelta

SANCIONADOS_FILE = "postulaciones_sancionados.json"

# --- Utilidades para sancionados ---
def cargar_sancionados():
    try:
        with open(SANCIONADOS_FILE, "r") as f:
            return json.load(f)
    except Exception:
        return {}

def guardar_sancionados(sancionados):
    # Guardado legible y consistente
    with open(SANCIONADOS_FILE, "w", encoding="utf-8") as f:
        json.dump(sancionados, f, ensure_ascii=False, indent=2)

def esta_sancionado(user_id):
    sancionados = cargar_sancionados()
    if str(user_id) in sancionados:
        hasta = datetime.fromisoformat(sancionados[str(user_id)])
        if datetime.utcnow() < hasta:
            return hasta
        else:
            # Expiró sanción, la quitamos
            sancionados.pop(str(user_id))
            guardar_sancionados(sancionados)
    return None

def sancionar(user_id, dias=30):
    sancionados = cargar_sancionados()
    hasta = datetime.utcnow() + timedelta(days=dias)
    sancionados[str(user_id)] = hasta.isoformat()
    guardar_sancionados(sancionados)

# --- MODALS y lógica principal ---
class PostulacionModal(Modal):
    def __init__(self, tipo):
        super().__init__(title=f"📝 Postulación - {tipo}")
        self.tipo = tipo
        self.add_item(TextInput(label="Nombre completo", custom_id="nombre", required=True, max_length=100))
        self.add_item(TextInput(label="Edad", custom_id="edad", required=True, max_length=3))
        # usar TextStyle.long para inputs multilínea (parrafo)
        self.add_item(TextInput(label="Experiencia relevante", custom_id="exp", style=discord.TextStyle.long, required=True, max_length=500))
        self.add_item(TextInput(label="¿Por qué quieres postular?", custom_id="motivo", style=discord.TextStyle.long, required=True, max_length=500))

    async def callback(self, interaction: discord.Interaction):
        try:
            datos = {c.custom_id: c.value for c in self.children}
            embed = discord.Embed(
                title=f"¡Gracias por tu interés en postularte como {self.tipo}!",
                description="Tus datos han sido recibidos correctamente.\n\n"
                            "Pulsa **Aceptar** si quieres continuar con la postulación oficial y responder una entrevista.\n"
                            "O pulsa **Rechazar** si prefieres no seguir con el proceso.",
                color=discord.Color.blurple()
            )
            embed.add_field(name="👤 Nombre", value=datos["nombre"], inline=False)
            embed.add_field(name="🎂 Edad", value=datos["edad"], inline=False)
            embed.add_field(name="💼 Experiencia", value=datos["exp"], inline=False)
            embed.add_field(name="❓ Motivo", value=datos["motivo"], inline=False)
            embed.set_footer(text="J.A.R.V.I.S X | Sistema de postulaciones")

            # Botones Aceptar y Rechazar
            view = PostulacionDecisionView(self.tipo, datos, interaction.user.id)

            await interaction.user.send(embed=embed, view=view)
            await interaction.response.send_message("✅ Te envié un mensaje privado para continuar tu postulación.", ephemeral=True)
        except discord.Forbidden:
            if not interaction.response.is_done():
                await interaction.response.send_message("⚠️ No puedo enviarte MD. Por favor, activa tus mensajes privados.", ephemeral=True)
        except Exception as e:
            traceback.print_exc()
            if not interaction.response.is_done():
                await interaction.response.send_message(f"❌ Error inesperado: {e}", ephemeral=True)

class PostulacionDecisionView(View):
    def __init__(self, tipo, datos, user_id):
        super().__init__(timeout=300)
        self.tipo = tipo
        self.datos = datos
        self.user_id = user_id

        # Los botones se definen mediante los decoradores @discord.ui.button más abajo;
        # no añadirlos manualmente para evitar duplicados.

    @discord.ui.button(label="Aceptar", style=discord.ButtonStyle.success, custom_id="aceptar", row=0)
    async def aceptar(self, interaction: discord.Interaction, button: Button):
        # Sólo el autor original puede pulsar estos botones
        if interaction.user.id != self.user_id:
            await interaction.response.send_message("⚠️ Sólo el autor de la postulación puede interactuar con estos botones.", ephemeral=True)
            return
        await interaction.response.edit_message(content="✅ ¡Perfecto! Comenzamos la entrevista...", view=None)
        await self.iniciar_entrevista(interaction)

    @discord.ui.button(label="Rechazar", style=discord.ButtonStyle.danger, custom_id="rechazar", row=0)
    async def rechazar(self, interaction: discord.Interaction, button: Button):
        # Sólo el autor original puede pulsar estos botones
        if interaction.user.id != self.user_id:
            await interaction.response.send_message("⚠️ Sólo el autor de la postulación puede interactuar con estos botones.", ephemeral=True)
            return
        sancionar(self.user_id, dias=30)
        await interaction.response.edit_message(content="❌ Por chistoso quedas sancionado de las postulaciones un mes. No podrás postularte de nuevo hasta que pase ese tiempo.", view=None)

    async def iniciar_entrevista(self, interaction):
        # Preguntas de la entrevista
        preguntas = [
            "¿Cuál consideras que es tu mayor fortaleza?",
            "¿Cómo actuarías ante un conflicto en el staff?",
            "¿Qué aportarías al equipo si eres seleccionado?",
        ]
        respuestas = {}

        def check(m):
            return m.author.id == self.user_id and isinstance(m.channel, discord.DMChannel)

        for pregunta in preguntas:
            await interaction.user.send(f"**Pregunta:** {pregunta}\nEscribe tu respuesta:")
            try:
                msg = await interaction.client.wait_for("message", timeout=180, check=check)
                respuestas[pregunta] = msg.content
            except Exception:
                await interaction.user.send("⏱️ Tiempo excedido, entrevista cancelada. Si quieres postularte de nuevo, vuelve a iniciar el proceso.")
                return

        resumen = discord.Embed(
            title="🎉 ¡Entrevista completada!",
            description="Gracias por responder a todas las preguntas. El staff revisará tu solicitud y te contactará pronto.",
            color=discord.Color.green()
        )
        for p, r in respuestas.items():
            resumen.add_field(name=p, value=r, inline=False)

        await interaction.user.send(embed=resumen)

class Postulaciones(commands.Cog):
    def __init__(self, bot):
        self.bot = bot

    @commands.command(name="p", help="Abre el panel de postulaciones")
    async def panel_postulacion(self, ctx):
        """Comando principal para iniciar el proceso de postulación."""
        sancionado_hasta = esta_sancionado(ctx.author.id)
        if sancionado_hasta:
            delta = sancionado_hasta - datetime.utcnow()
            dias = delta.days + 1
            await ctx.send(f"🚫 No puedes postularte. Te quedan {dias} días de sanción.", delete_after=10)
            return

        embed = discord.Embed(
            title="📋 Panel de Postulaciones",
            description="Selecciona el tipo de postulación para comenzar:",
            color=discord.Color.blue()
        )
        options = [
            discord.SelectOption(label="Staff", description="Postúlate para el staff general", emoji="🛡️"),
            discord.SelectOption(label="Moderador", description="Postúlate como moderador del servidor", emoji="🔨"),
            discord.SelectOption(label="Desarrollador", description="Postúlate como desarrollador", emoji="💻"),
            discord.SelectOption(label="Diseñador", description="Postúlate como diseñador gráfico", emoji="🎨"),
        ]
        select = Select(placeholder="Elige una categoría", options=options, min_values=1, max_values=1)

        # Forzar una selección y usar values desde interaction.data para mayor robustez
        async def select_callback(interaction: discord.Interaction):
            selected = interaction.data.get("values", [None])[0]
            if not selected:
                await interaction.response.send_message("⚠️ No se seleccionó ninguna categoría.", ephemeral=True)
                return
            await interaction.response.send_modal(PostulacionModal(selected))

        select.callback = select_callback
        view = View()
        view.add_item(select)
        await ctx.send(embed=embed, view=view)

async def setup(bot):
    await bot.add_cog(Postulaciones(bot))